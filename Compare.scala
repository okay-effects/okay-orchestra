//> using scala 3.3.8
//> using dep io.github.okay-effects::okay-effects-json-value:0.1.1
//> using repository https://okay-effects.github.io/okay-simple/maven
// THE AGENT RUN BESIDE THE OTHERS, task by task: plain CoT (base-q4.jsonl), the loop alone (runs/loop-<run>-out/<id>/
// result.json), the agent (runs/agent-q4.jsonl).
//   scala-cli run Compare.scala Tasks.scala Hard.scala --server=false --main-class compare -- tasks1.jsonl runs/agent-q4.jsonl loop39h
import okay.effects.json.Json
import java.nio.file.{Files, Path}

@main def compare(tasksFile: String, agentFile: String, loopRun: String): Unit =
  val tasks = scala.io.Source.fromFile(tasksFile).getLines().filter(_.trim.nonEmpty).map(readTask).map(t => t._1 -> t).toMap
  val base = scala.io.Source.fromFile("base-q4.jsonl").getLines().filter(_.trim.nonEmpty).map(Json.fromText)
    .map(j => j("id").string -> j("answer").string).toMap
  println("| task | plain CoT | loop alone | agent | agent called the loop | agent wall s | loop s |")
  println("|---|---|---|---|---|---|---|")
  var n = 0; var b = 0; var l = 0; var a = 0
  for line <- scala.io.Source.fromFile(agentFile).getLines() if line.trim.nonEmpty do
    val j = Json.fromText(line)
    val id = j("id").string
    tasks.get(id).foreach { (_, _, _, ans) =>
      n += 1
      val bRight = base.get(id).map(check(ans, _))
      val res = Path.of(s"runs/loop-$loopRun-out/$id/result.json")
      val lRight = if Files.exists(res) then Json.fromText(Files.readString(res)).field("answer").map(x =>
        check(ans, x.render.stripPrefix("\"").stripSuffix("\""))) else None
      // the agent writes markdown: `**Nurse**` is the word nurse (the checker reads the last word as it stands)
      val plain = j("reply").string.replace("*", "")
      val aRight = check(ans, plain) || check(ans, plain.linesIterator.find(_.trim.nonEmpty).getOrElse(""))  // its answer first
      if bRight.contains(true) then b += 1
      if lRight.contains(true) then l += 1
      if aRight then a += 1
      def m(o: Option[Boolean]) = o.fold("-")(x => if x then "right" else "wrong")
      println(s"| $id | ${m(bRight)} | ${m(lRight)} | ${m(Some(aRight))} | ${j("loop_calls").int} | " +
        f"${j("wall_ms").long / 1000.0}%.0f | " + (if j("loop_ms").long < 0 then "-" else f"${j("loop_ms").long / 1000.0}%.0f") + " |")
    }
  println(s"| **total** | $b/$n | $l/$n | $a/$n | | | |")
