//> using scala 3.3.8
// WHERE A WRONG ORCHESTRATOR ANSWER CAME FROM, read from the trace (Orchestrate's ORCH_TRACE, now written by default
// beside the answers as <answers>.trace.jsonl): a task is ok, a bad plan, a failed node, an assembly (a node had the
// right value, the answer did not) or a wrong value in a node (the plan's or the executor's - the goals judge that).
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

/** every string value of a key, in order (a node's `value`, `status`) */
def all(json: String, key: String): Vector[String] =
  val r = (""""""" + key + """":"((?:[^"\\]|\\.)*)"""").r
  r.findAllMatchIn(json).map(m => unesc(m.group(1))).toVector

@main def attribute(tasksFile: String, traceFile: String): Unit =
  /** a run's first line is a header (the models, the parameters): it has no id */
  def isHeader(line: String): Boolean = field(line, "id").isEmpty
  val tasks = Source.fromFile(tasksFile).getLines().filter(_.trim.nonEmpty).filterNot(isHeader).map(readTask).toList
  val traces = Source.fromFile(traceFile).getLines().filter(_.trim.nonEmpty).filterNot(isHeader)
    .map(l => field(l, "id") -> l).toMap
  val counts = scala.collection.mutable.LinkedHashMap.empty[String, Int].withDefaultValue(0)
  for (id, area, lv, a) <- tasks do
    val (kind, detail) = traces.get(id) match
      case None => ("no trace", "")
      case Some(l) =>
        val answer = field(l, "answer")
        val ending = field(l, "ending")
        val values = all(l, "value")
        val statuses = all(l, "status")
        val proved = values.exists(v => check(a, v))
        val failed = statuses.contains("Failed")
        val failedLast = statuses.lastOption.contains("Failed")
        val kind =
          if check(a, answer) then "ok"
          else if ending.startsWith("no plan") || ending.startsWith("Rejected") then "plan"
          else if proved && failedLast then "assembly"
          else if proved then "wrong final step"
          else if failed then "node failed"
          else "wrong value"
        (kind, s"ending=${ending.take(28)} answer=${answer.take(24)}" + (if proved then "  (a node had it)" else ""))
    counts(kind) += 1
    println(f"$id%-22s $kind%-12s $detail")
  println(counts.toList.map((k, v) => s"$k $v").mkString(", "))
