//> using dep io.github.okay-effects::okay-effects-json-value:0.1.2-SNAPSHOT
// which loop answers are exact (a solver proved them): ids that need the agentic fallback go to stdout
import okay.effects.json.Json
import java.nio.file.{Files, Path}
@main def pick(dir: String, outFile: String): Unit =
  val lines = Files.readAllLines(Path.of(outFile)).toArray.toList.map(_.toString).filter(_.trim.nonEmpty)
  lines.foreach { l =>
    val j = Json.fromText(l); val id = j("id").string
    val res = Path.of(dir, id, "result.json")
    val exact = j("ending").string == "answered" && Files.exists(res) &&
      !Json.fromText(Files.readString(res))("because").list.exists(_.string.startsWith("model-check"))
    if !exact then println(id) }
