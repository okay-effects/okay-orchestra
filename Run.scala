//> using scala 3.3.8
// BASELINE: each task as ONE request to an OpenAI-compatible endpoint (okay-mlx, weft serve): plain chain of thought.
//   scala-cli run Run.scala --server=false -- http://127.0.0.1:8091 <model> tasks.jsonl answers.jsonl [max_tokens]
// The model sees the prompt only (the answers stay in the tasks file); the reply goes to the answers file whole, the
// checker (Tasks.scala check) reads its last number or word.
import java.net.URI
import java.net.http.{HttpClient, HttpRequest, HttpResponse}
import java.nio.file.{Files, Path}

def esc(s: String) = s.flatMap { case '"' => "\\\""; case '\\' => "\\\\"; case '\n' => "\\n"; case c => c.toString }

def unesc(s: String): String =
  val b = new StringBuilder; var i = 0
  while i < s.length do
    if s(i) == '\\' && i + 1 < s.length then
      s(i + 1) match
        case 'n' => b += '\n'; i += 2
        case 't' => b += '\t'; i += 2
        case 'u' => b += Integer.parseInt(s.substring(i + 2, i + 6), 16).toChar; i += 6
        case c => b += c; i += 2
    else { b += s(i); i += 1 }
  b.toString

@main def run(endpoint: String, model: String, tasksFile: String, out: String, maxTokens: String = "4000"): Unit =
  val http = HttpClient.newHttpClient()
  val sys = "Solve the task. Think step by step but briefly, and end with a line 'Answer: <your answer>'."
  val lines = scala.io.Source.fromFile(tasksFile).getLines().filter(_.trim.nonEmpty).toList
  // a run that was cut (a model service updated under it) is resumed: the ids already answered are skipped
  val seen = if Files.exists(Path.of(out)) then """"id":"([^"]*)"""".r.findAllMatchIn(Files.readString(Path.of(out))).map(_.group(1)).toSet else Set.empty[String]
  val w = Files.newBufferedWriter(Path.of(out), java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND)
  for (l, n) <- lines.zipWithIndex if !seen(""""id":"([^"]*)"""".r.findFirstMatchIn(l).get.group(1)) do
    val id = """"id":"([^"]*)"""".r.findFirstMatchIn(l).get.group(1)
    val prompt = """"prompt":"((?:[^"\\]|\\.)*)"""".r.findFirstMatchIn(l).get.group(1)   // still escaped: goes back as it is
    val body = s"""{"model":"$model","temperature":0,"max_tokens":$maxTokens,"messages":[{"role":"system","content":"${esc(sys)}"},{"role":"user","content":"$prompt"}]}"""
    val t0 = System.nanoTime()
    val resp = post(http, endpoint + "/v1/chat/completions", body)
    val content = field(resp, "content")
    val toks = """"completion_tokens":(\d+)""".r.findFirstMatchIn(resp).map(_.group(1)).getOrElse("?")
    val tail = content.split("</think>").last
    w.write(s"""{"id":"$id","answer":"${esc(tail)}","tokens":$toks}\n"""); w.flush()
    System.err.println(f"[${n + 1}/${lines.size}] $id $toks tokens ${(System.nanoTime() - t0) / 1e9}%.0f s")
  w.close()

/** the string value of the first `"name":"…"` in a JSON text, unescaped (a scan: a regex over a long reply overflows the stack) */
def field(json: String, name: String): String =
  val key = s""""$name":""""
  val at = json.indexOf(key)
  if at < 0 then ""
  else
    var i = at + key.length; val b = new StringBuilder
    while i < json.length && json(i) != '"' do
      if json(i) == '\\' && i + 1 < json.length then { b ++= json.substring(i, i + 2); i += 2 } else { b += json(i); i += 1 }
    unesc(b.toString)

/** a POST through a restart of the service: a refused or dropped connection or an HTTP 5xx is tried again (1 s, doubling
 * to 15 s, for RETRY_SECONDS, default 900) */
def post(http: HttpClient, url: String, body: String): String =
  val limit = sys.env.get("RETRY_SECONDS").flatMap(_.toIntOption).getOrElse(900) * 1000L
  val start = System.currentTimeMillis()
  var pause = 1000L
  var result: Option[String] = None
  while result.isEmpty do
    try
      val r = http.send(HttpRequest.newBuilder(URI.create(url)).header("content-type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString())
      if r.statusCode >= 500 then throw java.io.IOException(s"HTTP ${r.statusCode}")
      result = Some(r.body())
    catch case e: java.io.IOException if System.currentTimeMillis() - start + pause < limit =>
      System.err.println(s"[post] ${e.getClass.getSimpleName}: ${String.valueOf(e.getMessage).take(80)}; again in ${pause / 1000} s")
      Thread.sleep(pause); pause = math.min(pause * 2, 15000L)
  result.get
