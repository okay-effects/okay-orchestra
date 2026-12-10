//> using scala 3.3.8
// TEACHING DATA FROM RIGHT ANSWERS: the exchanges (planner and executors) of the tasks the checker accepted, as
// training examples for a small model (rejection sampling: the exact check is the teacher, not a person).
//   okay-weft: ORCH_SFT=sft.jsonl sbt "graphJVM/runMain weft.graph.orchestrate ... tasks1.jsonl answers.jsonl"
//   scala-cli run Tasks.scala Distill.scala --server=false --main-class distill -- \
//     tasks1.jsonl answers.jsonl sft.jsonl out.jsonl [planner|executor|all]
// An exchange that answers a retry ("failed:", "Fix it", "was refused") is a repair, not a first try: kept only when
// the task was right, and written with `"repair":true` so a trainer may weigh it apart.
import scala.io.Source

@main def distill(tasksFile: String, answersFile: String, sftFile: String, out: String, role: String = "all"): Unit =
  def lines(f: String) = Source.fromFile(f).getLines().filter(_.trim.nonEmpty).toVector
  val tasks = lines(tasksFile).map(readTask).map((id, _, _, a) => id -> a).toMap
  val answers = lines(answersFile).map(l => field(l, "id") -> field(l, "answer")).toMap
  val right = tasks.collect { case (id, a) if answers.get(id).exists(check(a, _)) => id }.toSet
  val w = new java.io.PrintWriter(out)
  val only = if Set("planner", "executor").contains(role) then role else "all"   // scala-cli may append its own flags
  var kept = 0; var seen = 0
  for l <- lines(sftFile) do
    val id = field(l, "id")
    val parts = l.split("""\{"role":""").drop(1).map("""{"role":""" + _)
    for p <- parts do
      seen += 1
      val r = field(p, "role")
      if right(id) && (only == "all" || only == r) then
        val user = field(p, "user")
        val repair = user.contains("failed:") || user.contains("Fix it") || user.contains("was refused")
        w.println(s"""{"id":"$id","role":"$r","repair":$repair,"system":"${Json.esc(field(p, "system"))}",""" +
          s""""prompt":"${Json.esc(user)}","completion":"${Json.esc(field(p, "reply"))}"}""")
        kept += 1
  w.close()
  System.err.println(s"$kept of $seen exchanges kept, from ${right.size} right tasks of ${tasks.size}")
