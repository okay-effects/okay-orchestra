//> using scala 3.3.8
//> using dep io.github.okay-effects::okay-effects-json-value:0.1.1
//> using repository https://okay-effects.github.io/okay-simple/maven
// the composite's router asked directly (as weft.app.Composite.route asks): one question per run, KINDS its options;
// run tools.txt with KINDS=yes,no and solve.txt with KINDS=solve,pass over cases.tsv
import okay.effects.json.Json
import java.net.URI
import java.net.http.{HttpClient, HttpRequest, HttpResponse}
@main def router(system: String, file: String): Unit =
  val http = HttpClient.newHttpClient()
  val sys = java.nio.file.Files.readString(java.nio.file.Path.of(system)).trim
  for line <- scala.io.Source.fromFile(file).getLines() if line.contains("\t") do
    val Array(want, text) = line.split("\t", 2)
    val body = Json.obj("model" -> Json.str("mlx-community/Qwen4-35B-A3B-oQ4e-mtp"), "temperature" -> Json.num(0),
      "max_tokens" -> Json.num(4), "messages" -> Json.arr(
        Json.obj("role" -> Json.str("system"), "content" -> Json.str(sys)),
        Json.obj("role" -> Json.str("user"), "content" -> Json.str(s"The message:\n\n$text"))),
      "response_format" -> Json.obj("type" -> Json.str("weft_grammar"), "name" -> Json.str("options"),
        "kind" -> Json.str(scala.sys.env.getOrElse("KINDS", "solve,pass")))).render
    val t0 = System.nanoTime()
    val r = http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:8090/v1/chat/completions"))
      .header("Content-Type", "application/json").header("User-Agent", "router-check")
      .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString())
    val got = Json.fromText(r.body)("choices").list.head("message")("content").string.split("</think>").last.trim
    val ok = if (if got.toLowerCase.startsWith("solve") then "solve" else "pass") == want then "ok " else "BAD"
    println(f"$ok want=$want%-5s got=$got%-6s ${(System.nanoTime() - t0) / 1e9}%.1f s  ${text.take(70)}")
