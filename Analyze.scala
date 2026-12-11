//> using scala 3.3.8
// ONE RUN AGAINST ANOTHER, per task: was the baseline right, was the orchestrator right, and what did the
// orchestrator spend (tokens, planner against executors, plan nodes, how the run ended)?
//   scala-cli run Tasks.scala Analyze.scala --server=false --main-class analyze -- \
//     tasks1.jsonl base-4b.jsonl orch-q4-grammar.jsonl
// The task file keeps the key; the answer files are what a runner wrote (Run.scala, or okay-weft's orchestrate).
import scala.io.Source

/** the number after `"name":` (a scan, as `field` for strings) */
def number(json: String, name: String): String =
  val key = s""""$name":"""
  val at = json.indexOf(key)
  if at < 0 then "" else json.substring(at + key.length).takeWhile(c => c.isDigit || c == '.' || c == '-')

@main def analyze(tasksFile: String, baseFile: String, orchFile: String): Unit =
  /** a run's first line is a header (the models, the parameters): it has no id */
  def isHeader(line: String): Boolean = field(line, "id").isEmpty
  def lines(f: String) = Source.fromFile(f).getLines().filter(_.trim.nonEmpty).filterNot(isHeader).toVector
  /** what made a run file (its header), so a report says which models it is about; nothing for the older files */
  def made(f: String): String =
    val h = Source.fromFile(f).getLines().find(isHeader).getOrElse("")
    val models = List("planner", "executor").flatMap(k => Some(field(h, k)).filter(_.nonEmpty).map(v => s"$k=$v"))
    val limit = number(h, "limit")
    if h.isEmpty then "" else "  (" + (models ++ (if limit.isEmpty then Nil else List(s"limit=$limit"))).mkString(" ") + ")"
  val tasks = lines(tasksFile).map(readTask).toList
  val base = lines(baseFile).map(l => field(l, "id") -> field(l, "answer")).toMap
  val orchLines = lines(orchFile)
  val orch = orchLines.map(l => field(l, "id") -> field(l, "answer")).toMap
  val meta = orchLines.map(l => field(l, "id") -> l).toMap
  println(s"base $baseFile${made(baseFile)}")
  println(s"orch $orchFile${made(orchFile)}")
  var both = 0; var onlyBase = 0; var onlyOrch = 0; var neither = 0
  var tokRight = 0L; var tokWrong = 0L; var nRight = 0; var nWrong = 0
  for (id, area, lv, a) <- tasks do
    val b = base.get(id).exists(check(a, _))
    val o = orch.get(id).exists(check(a, _))
    val m = meta.getOrElse(id, "")
    val toks = number(m, "tokens").toIntOption.getOrElse(0)
    val plan = number(m, "planner").toIntOption.getOrElse(0)
    val exec = number(m, "executors").toIntOption.getOrElse(0)
    val nodes = number(m, "nodes").toIntOption.getOrElse(0)
    val ending = field(m, "ending")
    if o then { tokRight += toks; nRight += 1 } else { tokWrong += toks; nWrong += 1 }
    (b, o) match
      case (true, true) => both += 1
      case (true, false) => onlyBase += 1
      case (false, true) => onlyOrch += 1
      case _ => neither += 1
    println(s"${area.padTo(11, ' ')} L$lv base=${if b then "ok" else "--"} orch=${if o then "ok" else "--"} " +
      f"tok $toks%5d plan $plan%4d exec $exec%4d nodes $nodes%2d " + s"$ending  $id")
  println(s"both $both, only baseline $onlyBase, only orchestrator $onlyOrch, neither $neither")
  println(f"orchestrator tokens: right ${if nRight > 0 then tokRight / nRight else 0}%d a task ($nRight), " +
    f"wrong ${if nWrong > 0 then tokWrong / nWrong else 0}%d ($nWrong)")
