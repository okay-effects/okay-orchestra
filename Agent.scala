//> using scala 3.3.8
//> using dep io.github.okay-effects::okay-effects-json-value:0.1.1
//> using repository https://okay-effects.github.io/okay-simple/maven
// THROUGH AN AGENT: each task asked as it is to an agent with the weft-graph door (free to call `loop_solve` or not),
// in one fixed working directory (its system prompt the same each run: warm on the gateway). Two fronts:
//   opencode   — `opencode run --format json` (a 13k-token system prompt; the door from its global config)
//   opencode-solve — the same with its agent `solve` (a short prompt: loop_solve first; solve-cwd/opencode.json)
//   okay-agent — `okay-agent --unattended` (a ~1.9k-token prompt; the door from .mcp.json in
//                ~/.cache/okay-orchestra/light-cwd)
//   scala-cli run Agent.scala Tasks.scala Hard.scala --server=false --main-class agent -- \
//     tasks.jsonl out.jsonl <ids> <model> <opencode|opencode-solve|okay-agent>
// `ids`: a comma list of ids, or a level like L2 (every task of that level), or all. All arguments given (a default
// one is refused by the main's parser). Per task one line: the agent's final text, whether it is right (Tasks.scala
// check, markdown dropped), the loop's calls and whether the loop's own answer is right, the wall time and (opencode)
// the time inside loop_solve. A cut run resumes (ids done are skipped).
import okay.effects.json.Json
import java.nio.file.{Files, Path, StandardOpenOption}

def q(s: String) = Json.print(Json.Str(s), false)

/** what one run of an agent gave: its final text, its loop_solve calls, the time inside them (-1: not known), the
 * loop's answers, whether it ended in time */
final case class Ran(reply: String, loopCalls: Int, loopMs: Long, loopAnswers: Vector[String], finished: Boolean)

@main def agent(tasksFile: String, out: String, ids: String, model: String, front: String): Unit =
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
      val r = front match
        case "okay-agent" => lightRun(prompt, model)
        case "okay-agent-plain" => plainAgentRun(prompt, model)
        case "claude" => claudeRun(prompt, model)
        case "codex" => codexRun(prompt, model)
        case "opencode-solve" => opencodeRun(prompt, model, solve = true)
        case _ => opencodeRun(prompt, model)
      val wall = System.currentTimeMillis() - t0
      val right = check(answer, r.reply.replace("*", ""))   // markdown: `**Nurse**` is the word nurse
      val loopRight = r.loopAnswers.lastOption.map(a => check(answer, a))
      val line = s"""{"id":${q(id)},"area":${q(area)},"level":$level,"front":${q(front)},"right":$right,""" +
        s""""loop_calls":${r.loopCalls},"loop_right":${loopRight.fold("null")(_.toString)},""" +
        s""""wall_ms":$wall,"loop_ms":${r.loopMs},"finished":${r.finished},"reply":${q(r.reply.take(4000))}}"""
      Files.writeString(Path.of(out), line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND)
      println(f"$id%-24s right=$right%-5s loops=${r.loopCalls} loop_right=${loopRight.fold("-")(_.toString)}%-5s " +
        f"wall ${wall / 1000.0}%.0f s, loop ${r.loopMs / 1000.0}%.0f s")

/** a process run in `dir`, stdin empty (a pipe there: opencode waits to read the message from it), stderr dropped:
 * its stdout lines and whether it ended within 30 minutes */
def runIn(dir: Path, command: String*): (Vector[String], Boolean) = runWith(dir, Map.empty, command*)

def runWith(dir: Path, env: Map[String, String], command: String*): (Vector[String], Boolean) =
  Files.createDirectories(dir)
  val pb = ProcessBuilder(command*).directory(dir.toFile)
  env.foreach((k, v) => pb.environment().put(k, v))
  pb.redirectError(ProcessBuilder.Redirect.DISCARD)
  pb.redirectInput(java.io.File("/dev/null"))
  val p = pb.start()
  val lines = scala.io.Source.fromInputStream(p.getInputStream).getLines().toVector
  val finished = p.waitFor(30, java.util.concurrent.TimeUnit.MINUTES)
  if !finished then p.destroyForcibly()
  (lines, finished)

def cache(name: String) = Path.of(sys.props("user.home"), ".cache", "okay-orchestra", name)

/** opencode's events: the text parts, the tool parts calling loop_solve (their times and outputs). `solve`: its agent
 * `solve` (agents/solve-opencode.json, copied into its directory: a short prompt that sends a task to loop_solve first) */
def opencodeRun(prompt: String, model: String, solve: Boolean = false): Ran =
  if solve then   // the agent from the repository, so the run is the same anywhere
    Files.createDirectories(cache("solve-cwd"))
    Files.copy(Path.of("agents/solve-opencode.json"), cache("solve-cwd").resolve("opencode.json"),
      java.nio.file.StandardCopyOption.REPLACE_EXISTING)
  val (events, finished) = runIn(cache(if solve then "solve-cwd" else "agent-cwd"), Seq("opencode", "run",
    "--archived", "--auto", "--format", "json") ++ (if solve then Seq("--agent", "solve") else Nil) ++ Seq(
    "-m", model, prompt)*)
  val parts = events.flatMap(e => scala.util.Try(Json.fromText(e)).toOption).flatMap(_.field("part"))
  val texts = parts.filter(_.field("type").exists(_.string == "text")).flatMap(_.field("text")).map(_.string)
  val loops = parts.filter(p => p.field("type").exists(_.string == "tool") &&
    p.field("state").flatMap(_.field("input")).exists(_.render.contains("loop_solve")))
  val loopMs = loops.flatMap(_.field("state").flatMap(_.field("time"))).map { t =>
    t.field("end").map(_.long).getOrElse(0L) - t.field("start").map(_.long).getOrElse(0L)
  }.sum
  val answers = loops.flatMap(_.field("state").flatMap(_.field("output"))).map(_.string)
    .flatMap(o => """"answer"\s*:\s*"((?:[^"\\]|\\.)*)"""".r.findFirstMatchIn(o).map(_.group(1)))
  Ran(texts.mkString("\n"), loops.size, loopMs, answers, finished)

/** okay-agent: the answer from its stdout (after the last turn's numbers line); the calls from its journal (the
 * stdout shows a call's line only when it is short) */
def lightRun(prompt: String, model: String): Ran =
  val (lines, finished) = runIn(cache("light-cwd"), "okay-agent", "--unattended", "--model",
    model.stripPrefix("okay-mlx/"), "--turns", "8", prompt)
  val last = lines.lastIndexWhere(_.trim.matches("""\[\d+ in.*\]"""))
  val (calls, answers) = journalOf(prompt).fold((0, Vector.empty[String]))(loopCalls)
  Ran(lines.drop(last + 1).mkString("\n").trim, calls, -1L, answers, finished)

/** the newest okay-agent journal of the light directory whose task is this prompt */
def journalOf(prompt: String): Option[Path] =
  val dir = Path.of(sys.props("user.home"), ".okay-agent", "journals")
  if !Files.isDirectory(dir) then None
  else
    import scala.jdk.CollectionConverters.*
    Files.list(dir).iterator.asScala.filter(_.getFileName.toString.startsWith("light-cwd-")).toVector
      .sortBy(p => -Files.getLastModifiedTime(p).toMillis)
      .find(p => scala.util.Try(Json.fromText(Files.readAllLines(p).get(0)).field("task").map(_.string))
        .toOption.flatten.contains(prompt))

/** a journal's loop_solve acts: how many, the answers their results gave */
def loopCalls(journal: Path): (Int, Vector[String]) =
  import scala.jdk.CollectionConverters.*
  val acts = Files.readAllLines(journal).asScala.toVector.flatMap(l => scala.util.Try(Json.fromText(l)).toOption)
    .filter(j => j.field("k").exists(_.string == "act") && j.field("name").exists(_.string == "loop_solve"))
  (acts.size, acts.flatMap(_.field("obs")).map(_.string)
    .flatMap(o => """"answer"\s*:\s*"((?:[^"\\]|\\.)*)"""".r.findFirstMatchIn(o).map(_.group(1))))

/** the okay-agent lines of a run counted again from the journals (a run before `journalOf`: its calls read from
 * stdout, the long ones missed): loop_calls and loop_right rewritten, the rest as it was
 *   scala-cli run Agent.scala Tasks.scala Hard.scala --server=false --main-class recount -- run.jsonl a.jsonl,b.jsonl */
@main def recount(run: String, tasksList: String): Unit =
  val tasksFiles = tasksList.split(",").toSeq
  val tasks = tasksFiles.flatMap(f => scala.io.Source.fromFile(f).getLines().filter(_.trim.nonEmpty))
    .map(l => readTask(l)._1 -> (Json.fromText(l).field("prompt").get.string, readTask(l)._4)).toMap
  val lines = scala.io.Source.fromFile(run).getLines().filter(_.trim.nonEmpty).toVector.map { l =>
    val j = Json.fromText(l)
    tasks.get(j("id").string).filter(_ => j.field("front").exists(_.string == "okay-agent")) match
      case Some((prompt, answer)) =>
        val (n, answers) = journalOf(prompt).fold((0, Vector.empty[String]))(loopCalls)
        val lr = answers.lastOption.map(a => check(answer, a)).fold("null")(_.toString)
        l.replaceFirst(""""loop_calls":\d+""", s""""loop_calls":$n""")
          .replaceFirst(""""loop_right":(true|false|null)""", s""""loop_right":$lr""")
      case None => l
  }
  Files.writeString(Path.of(run), lines.mkString("", "\n", "\n"))
  lines.foreach(l => println(l.take(110)))

// ---- the composite model (okay-weft specs/composite.md) through each agent, nothing configured but the model ----

/** the composite's address (`weft composite`) */
def composite: String = sys.env.getOrElse("COMPOSITE_URL", "http://127.0.0.1:8095")

/** okay-agent pointed at a model's endpoint (`--url`), in a directory with no .mcp.json: no door, no tool of ours */
def plainAgentRun(prompt: String, model: String): Ran =
  val (lines, finished) = runIn(cache("plain-cwd"), "okay-agent", "--unattended", "--url", composite + "/v1",
    "--model", model, "--turns", "8", prompt)
  val last = lines.lastIndexWhere(_.trim.matches("""\[\d+ in.*\]"""))
  Ran(lines.drop(last + 1).mkString("\n").trim, 0, -1L, Vector.empty, finished)

/** Claude Code (`claude -p`, JSON out) with its Anthropic endpoint the composite's: the model for every request it
 * makes, the main and the small one */
def claudeRun(prompt: String, model: String): Ran =
  val env = Map("ANTHROPIC_BASE_URL" -> composite, "ANTHROPIC_AUTH_TOKEN" -> "local", "ANTHROPIC_MODEL" -> model,
    "ANTHROPIC_SMALL_FAST_MODEL" -> model, "ANTHROPIC_DEFAULT_HAIKU_MODEL" -> model,
    "CLAUDE_CODE_DISABLE_NONESSENTIAL_TRAFFIC" -> "1")
  val (lines, finished) = runWith(cache("claude-cwd"), env, "claude", "-p", "--output-format", "json", prompt)
  val reply = lines.flatMap(l => scala.util.Try(Json.fromText(l)).toOption).flatMap(_.field("result"))
    .map(_.string).lastOption.getOrElse(lines.mkString("\n"))
  Ran(reply, 0, -1L, Vector.empty, finished)

/** codex (`codex exec`) with a provider of the composite's Responses API, given on the command line (its config
 * untouched); the last message written to a file */
def codexRun(prompt: String, model: String): Ran =
  val dir = cache("codex-cwd")
  Files.createDirectories(dir)
  val last = dir.resolve("last.txt")
  Files.deleteIfExists(last)
  val (lines, finished) = runWith(dir, Map("OKAY_KEY" -> "local"), "codex", "exec", "--skip-git-repo-check", "-c",
    "model_provider=composite",
    "-c", s"""model_providers.composite={name="composite",base_url="$composite/v1",wire_api="responses",""" +
      """env_key="OKAY_KEY"}""",
    "-m", model, "--output-last-message", last.toString, prompt)
  val reply = if Files.exists(last) then Files.readString(last).trim else lines.mkString("\n")
  Ran(reply, 0, -1L, Vector.empty, finished)
