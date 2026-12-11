//> using scala 3.3.8
// WHERE A WRONG ORCHESTRATOR ANSWER CAME FROM, read from the trace (Orchestrate's ORCH_TRACE, now written by default
// beside the answers as <answers>.trace.jsonl): a task is ok, a bad plan (none or refused), a failed node, an assembly
// (the answer node failed while a node had the right value) or a wrong final step (the answer node gave another value).
// The answer node is found by its kind, not by its place, so extension nodes do not confuse it.
//   scala-cli run Tasks.scala Trace.scala --server=false --main-class attribute -- tasks1.jsonl orch-q4-q4.jsonl.trace.jsonl
import scala.io.Source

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

/** every string value of a key, in order (a node's `value`, `status`, `kind`) */
def all(json: String, key: String): Vector[String] =
  val r = (""""""" + key + """":"((?:[^"\\]|\\.)*)"""").r
  r.findAllMatchIn(json).map(m => unesc(m.group(1))).toVector

/** the number after `"name":` (a scan, as `all` for strings) */
def number(json: String, name: String): String =
  val key = s""""$name":"""
  val at = json.indexOf(key)
  if at < 0 then "" else json.substring(at + key.length).takeWhile(c => c.isDigit || c == '.' || c == '-')

@main def attribute(tasksFile: String, traceFile: String): Unit =
  /** a run's first line is a header (the models, the parameters): it has no id */
  def isHeader(line: String): Boolean = field(line, "id").isEmpty
  val tasks = Source.fromFile(tasksFile).getLines().filter(_.trim.nonEmpty).filterNot(isHeader).map(readTask).toList
  val traceLines = Source.fromFile(traceFile).getLines().filter(_.trim.nonEmpty).toVector
  // what made the run, when the file says it
  val header = traceLines.find(isHeader).getOrElse("")
  val models = List("planner", "executor").flatMap(k => Some(field(header, k)).filter(_.nonEmpty).map(v => s"$k=$v"))
  val limit = number(header, "limit")
  if header.nonEmpty then println(s"trace $traceFile  (${(models ++ (if limit.isEmpty then Nil else List(s"limit=$limit"))).mkString(" ")})")
  val traces = traceLines.filterNot(isHeader).map(l => field(l, "id") -> l).toMap
  val by = scala.collection.mutable.LinkedHashMap.empty[String, Vector[String]].withDefaultValue(Vector.empty)
  for (id, area, lv, a) <- tasks do
    val (kind, detail) = traces.get(id) match
      case None => ("no trace", "")
      case Some(l) =>
        val answer = field(l, "answer")
        val ending = field(l, "ending")
        val values = all(l, "value")
        val statuses = all(l, "status")
        val ai = all(l, "kind").indexOf("Answer")
        val ansStatus = if ai >= 0 && ai < statuses.size then statuses(ai) else ""
        val proved = values.exists(v => check(a, v))
        val ext = number(l, "extensions"); val refused = number(l, "refused")
        val kind =
          if check(a, answer) then "ok"
          else if ending.startsWith("no plan") || ending.startsWith("Rejected") then "plan"
          else if proved && ansStatus == "Failed" then "assembly"
          else if proved then "wrong final step"
          else if statuses.contains("Failed") then "node failed"
          else "wrong value"
        val more = (if ext.nonEmpty && ext != "0" then s" ext=$ext" else "") +
          (if refused.nonEmpty && refused != "0" then s" refused=$refused" else "") +
          (if proved && !check(a, answer) then "  (a node had it)" else "")
        (kind, s"ending=${ending.take(28)} answer=${answer.take(24)} answer-node=${ansStatus.take(8)}$more")
    by(kind) = by(kind) :+ id
    println(f"$id%-22s $kind%-12s $detail")
  println()
  for (k, ids) <- by do println(f"$k%-12s ${ids.size}%2d  ${ids.mkString(" ")}")
