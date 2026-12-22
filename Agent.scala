//> using scala 3.3.8
//> using dep io.github.okay-effects::okay-effects-json-value:0.1.1
//> using repository https://okay-effects.github.io/okay-simple/maven
// THROUGH AN AGENT: each task asked as it is to `opencode run` (the weft-graph door configured, the agent free to call
// `loop_solve` or not), one fixed working directory (its system prompt the same each run: warm on the gateway).
//   scala-cli run Agent.scala Tasks.scala --server=false --main-class agent -- tasks.jsonl out.jsonl [ids] [model]
// `ids`: a comma list of ids, or a level like L2 (every task of that level), or all. Per task one line: the agent's
// final text, whether it is right (Tasks.scala check), the loop's calls and whether the loop's own answer is right,
// the wall time and the time inside loop_solve. A cut run resumes (ids done are skipped).
import okay.effects.json.Json
import java.nio.file.{Files, Path, StandardOpenOption}

def q(s: String) = Json.print(Json.Str(s), false)

@main def agent(tasksFile: String, out: String, ids: String = "L2",
    model: String = "okay-mlx/mlx-community/Qwen4-35B-A3B-oQ4e-mtp"): Unit =
  val cwd = Path.of(sys.props("user.home"), ".cache", "okay-orchestra", "agent-cwd")
  Files.createDirectories(cwd)
  val lines = scala.io.Source.fromFile(tasksFile).getLines().filter(_.trim.nonEmpty).toList
  val chosen = lines.filter { l =>
    val (id, _, level, _) = readTask(l)
    ids == "all" || ids.split(',').contains(id) || ids == s"L$level"
  }
  val seen = if Files.exists(Path.of(out)) then
    """"id":"([^"]*)"""".r.findAllMatchIn(Files.readString(Path.of(out))).map(_.group(1)).toSet else Set.empty[String]
  for l <- chosen do
    val (id, area, level, answer) = readTask(l)
    if !seen(id) then
      val prompt = Json.fromText(l).field("prompt").get.string
      val t0 = System.currentTimeMillis()
      val pb = ProcessBuilder("opencode", "run", "--archived", "--auto", "--format", "json", "-m", model, prompt)
        .directory(cwd.toFile).redirectErrorStream(false)
      pb.redirectError(ProcessBuilder.Redirect.DISCARD)
      pb.redirectInput(java.io.File("/dev/null"))   // a pipe on stdin: opencode waits to read the message from it
      val p = pb.start()
      val events = scala.io.Source.fromInputStream(p.getInputStream).getLines().toVector
      val finished = p.waitFor(30, java.util.concurrent.TimeUnit.MINUTES)
      if !finished then p.destroyForcibly()
      val wall = System.currentTimeMillis() - t0
      val js = events.flatMap(e => scala.util.Try(Json.fromText(e)).toOption)
      val parts = js.flatMap(_.field("part"))
      val texts = parts.filter(_.field("type").exists(_.string == "text")).flatMap(_.field("text")).map(_.string)
      val loops = parts.filter(p => p.field("type").exists(_.string == "tool") &&
        p.field("state").flatMap(_.field("input")).exists(_.render.contains("loop_solve")))
      val loopMs = loops.flatMap(_.field("state").flatMap(_.field("time"))).map { t =>
        t.field("end").map(_.long).getOrElse(0L) - t.field("start").map(_.long).getOrElse(0L)
      }.sum
      val loopAnswers = loops.flatMap(_.field("state").flatMap(_.field("output"))).map(_.string)
        .flatMap(o => """"answer"\s*:\s*"((?:[^"\\]|\\.)*)"""".r.findFirstMatchIn(o).map(_.group(1)))
      val reply = texts.mkString("\n")
      val right = check(answer, reply.replace("*", ""))   // markdown: `**Nurse**` is the word nurse
      val loopRight = loopAnswers.lastOption.map(a => check(answer, a))
      val line = s"""{"id":${q(id)},"area":${q(area)},"level":$level,"right":$right,""" +
        s""""loop_calls":${loops.size},"loop_right":${loopRight.fold("null")(_.toString)},""" +
        s""""wall_ms":$wall,"loop_ms":$loopMs,"finished":$finished,"reply":${q(reply.take(4000))}}"""
      Files.writeString(Path.of(out), line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND)
      println(f"$id%-24s right=$right%-5s loops=${loops.size} loop_right=${loopRight.fold("-")(_.toString)}%-5s " +
        f"wall ${wall / 1000.0}%.0f s, loop ${loopMs / 1000.0}%.0f s")
