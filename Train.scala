//> using scala 3.3.8
//> using repository ivy2Local
//> using repository https://sergey-scherbina.github.io/mlx-scala/maven
//> using repository https://okay-effects.github.io/okay-simple/maven
//> using dep io.github.sergey-scherbina::mlx-scala-llm:0.1.0
//> using javaOpt --enable-native-access=ALL-UNNAMED -Dokm.lib=/Users/sergiy/work/my/mlx-scala/native-lib/out/lib
// A LORA FROM RIGHT ANSWERS: supervised fine-tuning of a small model on the lines Distill.scala kept (system, prompt,
// completion; the chat template with thinking off; only the completion's tokens are learned, ended by <|im_end|>).
//   scala-cli run Train.scala --server=false --main-class train -- <lines.jsonl> <repo> <adapter name> [epochs] [role]
// Writes ~/.okay-mlx/adapters/<name>/<org>--<model>.safetensors, which okay-mlx and Weft serve as `<repo>+<name>`.
import mlx.llm.{Adaptable, Chat, Lora, Model, Models}
import okay.effects.json.Json
import java.nio.file.{Files, Path}

private def msg(role: String, content: String) = Json.obj("role" -> Json.Str(role), "content" -> Json.Str(content))

@main def train(lines: String, repo: String, name: String, epochs: String = "2", role: String = "executor"): Unit =
  val only = if Set("planner", "executor").contains(role) then role else "executor"   // scala-cli may append flags
  val rows = scala.io.Source.fromFile(lines).getLines().filter(_.trim.nonEmpty).map(Json.fromText).toVector
    .filter(j => j("role").string == only)
  require(rows.nonEmpty, s"no $only lines in $lines")
  val dir = Models.snapshot(repo).getOrElse(sys.error(s"$repo not in the cache"))
  val chat = Chat.load(dir); val loaded = Model.load(dir, mapped = true); val tok = chat.tokenizer
  val end = tok.id("<|im_end|>")
  val ids = rows.map { j =>
    val p = chat.prompt(Vector(msg("system", j("system").string), msg("user", j("prompt").string)), Nil,
      Map("enable_thinking" -> false))
    (p, tok.encode(j("completion").string) :+ end) }
  System.err.println(s"${ids.size} examples, ${ids.map((p, a) => p.length + a.length).sum} tokens")
  val lora = Lora(loaded.asInstanceOf[Adaptable], rank = 16, projs = Seq("q", "k", "v", "o", "gate", "up", "down"),
    lr = 2e-4f)
  val rnd = scala.util.Random(5)
  val t0 = System.nanoTime()
  for e <- 1 to epochs.toInt do
    var sum = 0f; var k = 0
    for (p, a) <- rnd.shuffle(ids) do { sum += lora.step(p ++ a, p.length); k += 1 }
    System.err.println(f"epoch $e: $k examples, mean loss ${sum / math.max(1, k)}%.4f (${(System.nanoTime() - t0) / 1e9}%.0f s)")
  val out = Path.of(sys.props("user.home"), ".okay-mlx", "adapters", name)
  Files.createDirectories(out)
  lora.save(out.resolve(repo.replace("/", "--") + ".safetensors").toString)
  lora.close(); loaded.close()
  System.err.println(s"adapter: $out")
