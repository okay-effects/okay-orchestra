//> using scala 3.3.8
// A SET OF TASKS WITH EXACT ANSWERS, made by generators: each task has a prompt and a checkable answer, computed by
// the generator itself (simulation, closed form, exhaustive search) — no memorized benchmark, any number of fresh
// variants, a level (1..3) that raises the work a task needs.
//   scala-cli run Tasks.scala --server=false -- gen --seed 1 --per 2 > tasks.jsonl
//   scala-cli run Tasks.scala --server=false -- check tasks.jsonl answers.jsonl   (answers: {"id": "...", "answer": "..."} lines)
import scala.util.Random

enum Answer:
  case Num(v: Double, tol: Double)   // relative tolerance
  case Str(s: String)                // exact, trimmed, lower-cased
  case Ints(vs: List[Long])          // exactly these integers, in order

final case class Task(id: String, area: String, level: Int, prompt: String, answer: Answer)

object Gen:
  type G = (Random, Int) => Task
  private def pick[A](r: Random, xs: Seq[A]): A = xs(r.nextInt(xs.size))
  private def fmt(d: Double): String = if d == d.toLong then d.toLong.toString else BigDecimal(d).setScale(4, BigDecimal.RoundingMode.HALF_UP).toString

  // --- programming: what a program prints, how often a loop runs, where a key lands ---
  val trace: G = (r, lv) =>
    val a = 20 + r.nextInt(500); val n = 6 + 6 * lv + r.nextInt(6); val k = pick(r, Seq(3, 5, 7))
    var x = BigInt(a)
    for _ <- 1 to n do x = if x % 2 == 0 then x / 2 else x * k + 1
    Task("", "code", lv,
      s"A program: x = $a; repeat $n times: if x is even then x = x / 2 (integer) else x = x * $k + 1; then print x. " +
        "What does it print? Answer with the number only.", Answer.Num(x.toDouble, 0.0))

  val loops: G = (r, lv) =>
    val n = 8 + 4 * lv + r.nextInt(8); val c = 1 + r.nextInt(3); val m = pick(r, Seq(3, 4, 5))
    var cnt = 0L
    for i <- 0 until n; j <- i until n; if (i + j) % m == c % m do cnt += 1
    Task("", "code", lv, s"How many times is the statement count += 1 executed in: for i in 0 until $n: for j in i until $n: " +
      s"if (i + j) % $m == ${c % m}: count += 1 ? Answer with the number only.", Answer.Num(cnt.toDouble, 0.0))

  val probing: G = (r, lv) =>
    val m = pick(r, Seq(11, 13, 17)) + 6 * (lv - 1) ; val k = 5 + 3 * lv
    val keys = Seq.fill(k)(10 + r.nextInt(900)).distinct
    val table = Array.fill(m)(-1); var last = -1
    for key <- keys do { var i = key % m; while table(i) != -1 do i = (i + 1) % m; table(i) = key; last = i }
    Task("", "code", lv, s"A hash table of size $m with open addressing and linear probing (step +1, wrap around), " +
      s"h(key) = key mod $m. Keys inserted in order: ${keys.mkString(", ")}. At which index does the LAST key land? " +
      "Answer with the index (from 0) only.", Answer.Num(last.toDouble, 0.0))

  // --- engineering ---
  val resistors: G = (r, lv) =>
    val rs = List.fill(2 + lv)(pick(r, Seq(100, 220, 330, 470, 680, 1000)).toDouble)
    val par = 1.0 / rs.tail.map(1.0 / _).sum
    val total = rs.head + par
    val v = pick(r, Seq(5.0, 9.0, 12.0))
    Task("", "engineering", lv, s"A ${fmt(v)} V source drives resistor R1 = ${rs.head.toInt} ohm in series with a parallel group " +
      s"of ${rs.tail.map(_.toInt).mkString(", ")} ohm. What current flows from the source, in mA? Answer with the number, 2 significant digits are enough.",
      Answer.Num(v / total * 1000, 0.02))

  val beam: G = (r, lv) =>
    val l = pick(r, Seq(1.0, 1.5, 2.0, 3.0)); val p = pick(r, Seq(500.0, 1000.0, 2000.0)); val e = pick(r, Seq(70.0, 200.0))
    val b = pick(r, Seq(20.0, 30.0, 40.0)); val h = b * (1 + lv)  // mm
    val i = b * math.pow(h, 3) / 12 * 1e-12   // m^4
    val defl = p * math.pow(l, 3) / (48 * e * 1e9 * i) * 1000   // mm
    Task("", "engineering", lv, s"A simply supported beam of length ${fmt(l)} m carries a point load of ${p.toInt} N at mid-span. " +
      s"Rectangular section ${b.toInt} mm wide, ${h.toInt} mm high (bending about the horizontal axis), E = ${e.toInt} GPa. " +
      "Maximum deflection in mm? Answer with the number (2% tolerance).", Answer.Num(defl, 0.02))

  val amat: G = (r, lv) =>
    val h1 = pick(r, Seq(0.90, 0.95)); val t1 = pick(r, Seq(1.0, 2.0)); val h2 = pick(r, Seq(0.6, 0.8)); val t2 = pick(r, Seq(8.0, 12.0))
    val tm = pick(r, Seq(80.0, 100.0)); val h3 = 0.9
    val a = if lv == 1 then t1 + (1 - h1) * tm
      else if lv == 2 then t1 + (1 - h1) * (t2 + (1 - h2) * tm)
      else t1 + (1 - h1) * (t2 + (1 - h2) * (30.0 + (1 - h3) * tm))
    val levels = if lv == 1 then s"an L1 cache (hit rate ${fmt(h1)}, ${fmt(t1)} ns) then main memory (${fmt(tm)} ns)"
      else if lv == 2 then s"L1 (hit ${fmt(h1)}, ${fmt(t1)} ns), L2 (hit ${fmt(h2)}, ${fmt(t2)} ns), memory (${fmt(tm)} ns)"
      else s"L1 (hit ${fmt(h1)}, ${fmt(t1)} ns), L2 (hit ${fmt(h2)}, ${fmt(t2)} ns), L3 (hit ${fmt(h3)}, 30 ns), memory (${fmt(tm)} ns)"
    Task("", "engineering", lv, s"A memory hierarchy: $levels. A miss goes on to the next level; each level's time is paid whenever it is accessed. " +
      "Average memory access time in ns? Answer with the number (1% tolerance).", Answer.Num(a, 0.01))

  val subnet: G = (r, lv) =>
    val pre = 20 + r.nextInt(8) + (lv - 1); val ip = Seq(10, r.nextInt(256), r.nextInt(256), r.nextInt(256))
    val mask = if pre == 0 then 0L else (0xFFFFFFFFL << (32 - pre)) & 0xFFFFFFFFL
    val n = ip.foldLeft(0L)((a, b) => a * 256 + b); val net = n & mask; val bc = net | (~mask & 0xFFFFFFFFL)
    def dotted(x: Long) = (3 to 0 by -1).map(i => (x >> (8 * i)) & 255).mkString(".")
    Task("", "engineering", lv, s"Host ${ip.mkString(".")}/$pre: what is the BROADCAST address of its subnet? Answer as a dotted address only.",
      Answer.Str(dotted(bc)))

  // --- science ---
  val projectile: G = (r, lv) =>
    val v = pick(r, Seq(15.0, 20.0, 25.0, 30.0)); val ang = pick(r, Seq(30.0, 45.0, 60.0)); val h0 = if lv == 1 then 0.0 else pick(r, Seq(5.0, 10.0, 20.0))
    val g = 9.81; val vy = v * math.sin(math.toRadians(ang)); val vx = v * math.cos(math.toRadians(ang))
    val tFlight = (vy + math.sqrt(vy * vy + 2 * g * h0)) / g
    val range = vx * tFlight
    val ask = if lv == 3 then ("the horizontal distance travelled until it hits the ground, in m", range)
      else ("the maximum height above the ground, in m", h0 + vy * vy / (2 * g))
    Task("", "science", lv, s"A ball is thrown at ${fmt(v)} m/s at ${fmt(ang)} degrees above the horizontal from a height of ${fmt(h0)} m. " +
      s"Ignore air resistance, g = 9.81 m/s^2. What is ${ask._1}? Answer with the number (2% tolerance).", Answer.Num(ask._2, 0.02))

  val stoich: G = (r, lv) =>
    // 2 H2 + O2 -> 2 H2O ; N2 + 3 H2 -> 2 NH3 ; CH4 + 2 O2 -> CO2 + 2 H2O
    val rx = pick(r, Seq(("2 H2 + O2 -> 2 H2O", 2.016, 2, 31.998, 1, 18.015, 2, "H2", "O2", "H2O"),
      ("N2 + 3 H2 -> 2 NH3", 28.014, 1, 2.016, 3, 17.031, 2, "N2", "H2", "NH3")))
    val (eq, ma, ca, mb, cb, mp, cp, na, nb, np) = rx
    val ga = 2.0 + r.nextInt(20); val gb = 2.0 + r.nextInt(60)
    val molA = ga / ma; val molB = gb / mb
    val extent = math.min(molA / ca, molB / cb)
    val prod = extent * cp * mp
    Task("", "science", lv, s"Reaction $eq. ${fmt(ga)} g of $na (M = $ma g/mol) react with ${fmt(gb)} g of $nb (M = $mb g/mol) completely " +
      s"until one reagent runs out. M($np) = $mp g/mol. How many grams of $np form? Answer with the number (2% tolerance).", Answer.Num(prod, 0.02))

  val genetics: G = (r, lv) =>
    // dihybrid cross AaBb x AaBb ; probability of offspring with at least `k` dominant phenotypes combos
    val pDom = 0.75
    val n = 2 + lv  // offspring
    val k = 1 + r.nextInt(n)
    def binom(n: Int, k: Int) = (1 to k).foldLeft(1.0)((a, i) => a * (n - k + i) / i)
    // probability exactly k of n offspring show BOTH dominant traits (9/16 each)
    val p = 9.0 / 16
    val pr = binom(n, k) * math.pow(p, k) * math.pow(1 - p, n - k)
    Task("", "science", lv, s"Two AaBb parents (independent genes, A and B each completely dominant) have $n offspring. " +
      s"What is the probability that EXACTLY $k of them show the dominant phenotype for BOTH traits? Answer as a decimal (1% tolerance).",
      Answer.Num(pr, 0.01))

  // --- math / logic (the exploration-heavy ones: several routes, a search) ---
  val modular: G = (r, lv) =>
    val m = pick(r, Seq(7, 11, 13, 17, 19)); val a = 2 + r.nextInt(30); val e = (10 + r.nextInt(90)) * math.pow(10, lv - 1).toLong
    val ans = BigInt(a).modPow(BigInt(e), BigInt(m))
    Task("", "math", lv, s"What is $a^$e mod $m ? Answer with the number only.", Answer.Num(ans.toDouble, 0.0))

  val counting: G = (r, lv) =>
    val n = 5 + lv + r.nextInt(2); val s = 10 + 3 * lv + r.nextInt(5); val cap = 4 + lv
    // number of ordered n-tuples of integers in 1..cap with sum exactly s and no two neighbours equal
    var cnt = 0L
    def go(i: Int, sum: Int, prev: Int): Unit =
      if i == n then { if sum == s then cnt += 1 }
      else for v <- 1 to cap if v != prev && sum + v <= s do go(i + 1, sum + v, v)
    go(0, 0, -1)
    Task("", "math", lv, s"Count the sequences of $n integers, each from 1 to $cap, whose sum is exactly $s and in which no two neighbouring " +
      "numbers are equal. Answer with the number only.", Answer.Num(cnt.toDouble, 0.0))

  val assignment: G = (r, lv) =>
    val names = Vector("Ann", "Bob", "Cy", "Dee", "Eli", "Fay").take(3 + lv)
    val jobs = Vector("pilot", "nurse", "chef", "judge", "poet", "clerk").take(3 + lv)
    def perms(n: Int): List[List[Int]] = (0 until n).toList.permutations.toList
    val ps = perms(names.size)
    // clues until the solution is unique (a cap of 12 clues left assignment-L2-s7-1 of tasks1.jsonl with three
    // solutions, Eli nurse in two and pilot in one: only clues that cut are kept, so this ends)
    val truth = ps(r.nextInt(ps.size))
    var cands = ps; val clues = scala.collection.mutable.ListBuffer.empty[String]
    while cands.size > 1 do
      val i = r.nextInt(names.size); val j = r.nextInt(jobs.size)
      val holds = truth(i) == j
      val kept = cands.filter(p => (p(i) == j) == holds)
      if kept.size < cands.size then
        cands = kept
        clues += (if holds then s"${names(i)} is the ${jobs(j)}." else s"${names(i)} is not the ${jobs(j)}.")
    // an either/or clue style would be harder; kept simple: plain facts and exclusions
    val who = r.nextInt(names.size)
    Task("", "logic", lv, s"${names.size} people (${names.mkString(", ")}) have ${names.size} different jobs (${jobs.mkString(", ")}), one each. " +
      s"Facts: ${clues.mkString(" ")} Which job does ${names(who)} have? Answer with one word.", Answer.Str(jobs(truth(who))))

  // --- business ---
  val breakeven: G = (r, lv) =>
    val price = pick(r, Seq(25.0, 40.0, 60.0, 80.0)); val vc = price * pick(r, Seq(0.4, 0.5, 0.6)); val fixed = pick(r, Seq(12000.0, 30000.0, 48000.0))
    val target = if lv == 1 then 0.0 else pick(r, Seq(5000.0, 10000.0)); val tax = if lv == 3 then 0.2 else 0.0
    // units so that profit AFTER tax equals `target`
    val units = (fixed + target / (1 - tax)) / (price - vc)
    val extra = if tax > 0 then " and income tax of 20% on profit" else ""
    val after = if tax > 0 then " AFTER TAX" else ""
    Task("", "business", lv, s"A product sells for ${fmt(price)} with a variable cost of ${fmt(vc)} per unit; fixed costs are ${fmt(fixed)} per period$extra. " +
      s"How many units must be sold per period to reach a profit$after of ${fmt(target)}? Answer with the number (1% tolerance).", Answer.Num(units, 0.01))

  val npv: G = (r, lv) =>
    val rate = pick(r, Seq(0.05, 0.08, 0.10, 0.12)); val years = 2 + lv; val invest = pick(r, Seq(1000.0, 2000.0, 5000.0))
    val flows = List.fill(years)(math.round(invest * (0.3 + r.nextInt(5) * 0.1) * 100) / 100.0)
    val v = flows.zipWithIndex.map((c, i) => c / math.pow(1 + rate, i + 1)).sum - invest
    Task("", "business", lv, s"A project costs ${fmt(invest)} now and returns ${flows.map(fmt).mkString(", ")} " +
      s"at the ends of years 1 to $years. Discount rate ${(rate * 100).round}% a year. Net present value? Answer with the number (1% tolerance).",
      Answer.Num(v, 0.01))

  val eoq: G = (r, lv) =>
    val d = pick(r, Seq(1200.0, 2400.0, 5000.0, 12000.0)); val s = pick(r, Seq(25.0, 50.0, 100.0)); val h = pick(r, Seq(1.5, 2.0, 4.0))
    val q = math.sqrt(2 * d * s / h); val cost = if lv == 1 then q else d / q * s + q / 2 * h
    val ask = if lv == 1 then "The economic order quantity (units)?" else "The minimum total yearly cost of ordering plus holding (at the economic order quantity)?"
    Task("", "business", lv, s"Yearly demand ${fmt(d)} units, ordering cost ${fmt(s)} per order, holding cost ${fmt(h)} per unit per year. $ask " +
      "Answer with the number (1% tolerance).", Answer.Num(cost, 0.01))

  // --- data analysis: a table in the prompt ---
  private def table(rows: Seq[Seq[String]]): String = rows.map(_.mkString(" | ")).mkString("\n")
  val groupby: G = (r, lv) =>
    val regions = Vector("North", "South", "East", "West").take(2 + lv); val n = 8 + 6 * lv
    val data = Vector.fill(n)((pick(r, regions), pick(r, Seq("A", "B", "C")), 10 + r.nextInt(190)))
    val totals = regions.map(g => g -> data.filter(_._1 == g).map(_._3).sum)
    val (best, _) = totals.maxBy(_._2)
    val prod = pick(r, Seq("A", "B", "C"))
    val (q, a) =
      if lv < 3 then ("Which region has the largest total amount? Answer with its name.", Answer.Str(best))
      else (s"What is the total amount of product $prod in the region with the largest total? Answer with the number only.",
        Answer.Num(data.filter(d => d._1 == best && d._2 == prod).map(_._3).sum.toDouble, 0.0))
    Task("", "data", lv, "Sales records (region | product | amount):\n" + table(data.map(d => Seq(d._1, d._2, d._3.toString))) + "\n" + q, a)

  val stats: G = (r, lv) =>
    val n = 7 + 2 * lv + r.nextInt(3); val xs = Vector.fill(n)(5 + r.nextInt(95).toDouble)
    val mean = xs.sum / n; val sorted = xs.sorted
    val median = if n % 2 == 1 then sorted(n / 2) else (sorted(n / 2 - 1) + sorted(n / 2)) / 2
    val sd = math.sqrt(xs.map(x => (x - mean) * (x - mean)).sum / (n - 1))
    val (what, v) = lv match
      case 1 => ("the mean", mean)
      case 2 => ("the median", median)
      case _ => ("the sample standard deviation (n - 1 in the denominator)", sd)
    Task("", "data", lv, s"Values: ${xs.map(_.toInt).mkString(", ")}. What is $what? Answer with the number (1% tolerance).", Answer.Num(v, 0.01))

  val cagr: G = (r, lv) =>
    val start = pick(r, Seq(120.0, 250.0, 800.0)); val years = 3 + r.nextInt(5); val g = pick(r, Seq(0.04, 0.07, 0.11, 0.15))
    val end = math.round(start * math.pow(1 + g, years) * 100) / 100.0
    val growth = math.pow(end / start, 1.0 / years) - 1
    val (ask, answer) =
      if lv == 1 then ("the compound annual growth rate, in percent", growth * 100)
      else if lv == 2 then ("the total absolute increase over the period", end - start)
      else ("how many years it takes at this same yearly growth rate to DOUBLE", math.log(2) / math.log(1 + growth))
    Task("", "data", lv, s"A metric grows from ${fmt(start)} to ${fmt(end)} over $years years at a constant yearly rate. What is $ask? " +
      "Answer with the number (2% tolerance).", Answer.Num(answer, 0.02))

  // --- economics ---
  // --- units: the data in one unit, the answer in another (what an exact calc with SI dimensions is for) ---
  val speed: G = (r, lv) =>
    val kmh = pick(r, Seq(36, 54, 72, 90, 108)) + 6 * (lv - 1)
    val s = pick(r, Seq(2.5, 4.0, 7.5)) * lv
    Task("", "engineering", lv, s"A car goes at $kmh km/h for ${fmt(s)} s at a constant speed. How far does it go, " +
      s"in meters? Answer with the number only (m).", Answer.Num(kmh / 3.6 * s, 0.01))

  val pressure: G = (r, lv) =>
    val f = pick(r, Seq(120.0, 240.0, 360.0, 480.0)) * lv
    val a = pick(r, Seq(4.0, 6.0, 8.0))
    // N over cm^2: Pa = f / (a * 1e-4); the answer in kPa
    Task("", "engineering", lv, s"A force of ${fmt(f)} N presses on an area of ${fmt(a)} cm2. What is the pressure, " +
      s"in kPa? Answer with the number only (kPa).", Answer.Num(f / (a * 1e-4) / 1000, 0.01))

  val equilibrium: G = (r, lv) =>
    val a = 100.0 + r.nextInt(100); val b = 1.0 + r.nextInt(3); val c = 10.0 + r.nextInt(20); val d = 1.0 + r.nextInt(3)
    // demand Q = a - b P_buyer ; supply Q = c + d P_seller ; P_buyer = P_seller + t
    val t = if lv == 1 then 0.0 else pick(r, Seq(2.0, 5.0))
    val pSeller = (a - b * t - c) / (b + d); val pBuyer = pSeller + t; val q = c + d * pSeller
    val (what, v) = if lv == 3 then ("the equilibrium QUANTITY", q) else ("the equilibrium PRICE paid by buyers", pBuyer)
    val tax = if t > 0 then s", where P is the price sellers receive; buyers pay P plus a per-unit tax of ${fmt(t)}" else ""
    Task("", "economics", lv, s"Demand (as a function of the price buyers pay): Q = ${fmt(a)} - ${fmt(b)}P. Supply: Q = ${fmt(c)} + ${fmt(d)}P$tax. What is $what? " +
      "Answer with the number (1% tolerance).", Answer.Num(v, 0.01))

  val realrate: G = (r, lv) =>
    val nom = pick(r, Seq(0.05, 0.07, 0.09)); val inf = pick(r, Seq(0.02, 0.03, 0.04)); val amount = pick(r, Seq(1000.0, 5000.0)); val years = 2 + lv
    val v = amount * math.pow((1 + nom) / (1 + inf), years)
    Task("", "economics", lv, s"A deposit of ${fmt(amount)} earns ${(nom * 100).round}% a year (nominal, compounded yearly); inflation is ${(inf * 100).round}% a year. " +
      s"What is the deposit worth after $years years in PURCHASING POWER of today's money? Answer with the number (1% tolerance).", Answer.Num(v, 0.01))

  val elasticity: G = (r, lv) =>
    val p0 = pick(r, Seq(10.0, 20.0, 50.0)); val q0 = pick(r, Seq(200.0, 500.0)); val p1 = math.round(p0 * pick(r, Seq(1.1, 1.2, 0.9, 0.8)) * 100) / 100.0
    val e = pick(r, Seq(-0.5, -1.2, -2.0))
    val q1 = q0 * (1 + e * (p1 - p0) / p0)
    val (what, v) = if lv == 1 then ("the new quantity demanded", q1) else ("the percent change in revenue", (p1 * q1 - p0 * q0) / (p0 * q0) * 100)
    Task("", "economics", lv, s"Price elasticity of demand is ${fmt(e)} (assume the percentage change in quantity is the elasticity times the percentage change in price). " +
      s"Price changes from ${fmt(p0)} to ${fmt(p1)}; quantity was ${fmt(q0)}. What is $what? Answer with the number (2% tolerance).", Answer.Num(v, 0.02))

  val all: Vector[(String, G)] = Vector("trace" -> trace, "loops" -> loops, "probing" -> probing, "resistors" -> resistors,
    "beam" -> beam, "amat" -> amat, "subnet" -> subnet, "projectile" -> projectile, "stoich" -> stoich, "genetics" -> genetics,
    "modular" -> modular, "counting" -> counting, "assignment" -> assignment,
    "breakeven" -> breakeven, "npv" -> npv, "eoq" -> eoq, "groupby" -> groupby, "stats" -> stats, "cagr" -> cagr,
    "equilibrium" -> equilibrium, "realrate" -> realrate, "elasticity" -> elasticity,
    "speed" -> speed, "pressure" -> pressure)

object Json:
  def esc(s: String): String = s.flatMap { case '"' => "\\\""; case '\\' => "\\\\"; case '\n' => "\\n"; case c => c.toString }
  def task(t: Task): String =
    val a = t.answer match
      case Answer.Num(v, tol) => s"""{"kind":"num","value":$v,"tol":$tol}"""
      case Answer.Str(s) => s"""{"kind":"str","value":"${esc(s)}"}"""
      case Answer.Ints(vs) => s"""{"kind":"ints","value":[${vs.mkString(",")}]}"""
    s"""{"id":"${t.id}","area":"${t.area}","level":${t.level},"prompt":"${esc(t.prompt)}","answer":$a}"""

def check(a: Answer, reply: String): Boolean =
  val g = reply.trim
  a match
    case Answer.Str(s) => g.toLowerCase.stripSuffix(".").split("\\s+").lastOption.contains(s.toLowerCase) || g.toLowerCase.stripSuffix(".") == s.toLowerCase
    case Answer.Num(v, tol) =>
      // the last number in the reply is the answer (models explain before they answer)
      val nums = """-?\d+(?:\.\d+)?(?:[eE][-+]?\d+)?""".r.findAllIn(g.replace(",", "")).toList
      nums.lastOption.flatMap(_.toDoubleOption).exists(x => math.abs(x - v) <= tol * math.abs(v) + 1e-9)
    case Answer.Ints(vs) => """-?\d+""".r.findAllIn(g).map(_.toLong).toList == vs

/** a task line back: its id, area, level and answer (the key stays in the tasks file; a runner sends the prompt only) */
def readTask(line: String): (String, String, Int, Answer) =
  def str(k: String) = s""""$k"\\s*:\\s*"((?:[^"\\\\]|\\\\.)*)"""".r.findFirstMatchIn(line).map(_.group(1)).get
  val ans = line.substring(line.indexOf("\"answer\":") + 9)
  val kind = """"kind":"(\w+)"""".r.findFirstMatchIn(ans).map(_.group(1)).get
  val a = kind match
    case "num" => Answer.Num(""""value":(-?[\d.eE+-]+)""".r.findFirstMatchIn(ans).get.group(1).toDouble,
      """"tol":([\d.eE+-]+)""".r.findFirstMatchIn(ans).get.group(1).toDouble)
    case "str" => Answer.Str(""""value":"((?:[^"\\]|\\.)*)"""".r.findFirstMatchIn(ans).get.group(1))
    case _ => Answer.Ints(""""value":\[([^\]]*)\]""".r.findFirstMatchIn(ans).get.group(1).split(",").filter(_.nonEmpty).map(_.trim.toLong).toList)
  (str("id"), str("area"), """"level":(\d)""".r.findFirstMatchIn(line).get.group(1).toInt, a)

@main def main(args: String*): Unit =
  args.toList match
    case "gen" :: rest =>
      val opt = rest.grouped(2).collect { case List(k, v) => k -> v }.toMap
      val seed = opt.getOrElse("--seed", "1").toLong; val per = opt.getOrElse("--per", "2").toInt
      val levels = opt.getOrElse("--levels", "1,2,3").split(",").map(_.toInt).toList
      val r = new Random(seed)
      val gens = if opt.get("--set").contains("hard") then HardGen.all else Gen.all
      for (name, g) <- gens; lv <- levels; i <- 1 to per do
        val t = g(r, lv)
        println(Json.task(t.copy(id = s"$name-L$lv-s$seed-$i")))
    case "prompts" :: tasksFile :: _ =>   // only what a model may see: {"id", "prompt"}
      for l <- scala.io.Source.fromFile(tasksFile).getLines() if l.trim.nonEmpty do
        val p = """"prompt":"((?:[^"\\]|\\.)*)"""".r.findFirstMatchIn(l).get.group(1)
        println(s"""{"id":"${readTask(l)._1}","prompt":"$p"}""")
    case "oracle" :: tasksFile :: _ =>   // the key as answers: a self-test of the checker
      for l <- scala.io.Source.fromFile(tasksFile).getLines() if l.trim.nonEmpty do
        val (id, _, _, a) = readTask(l)
        val v = a match { case Answer.Num(x, _) => x.toString; case Answer.Str(s) => s; case Answer.Ints(vs) => vs.mkString(" ") }
        println(s"""{"id":"$id","answer":"$v"}""")
    case "check" :: tasksFile :: answersFile :: _ =>
      val tasks = scala.io.Source.fromFile(tasksFile).getLines().filter(_.trim.nonEmpty).map(readTask).toList
      val reply = scala.io.Source.fromFile(answersFile).getLines().filter(_.trim.nonEmpty).map { l =>
        val id = field(l, "id")
        val ans = field(l, "answer")
        id -> ans }.toMap
      val rows = tasks.map((id, area, lv, a) => (area, lv, reply.get(id).exists(check(a, _))))
      println(f"${rows.count(_._3)}/${rows.size} correct")
      for (id, _, _, key) <- tasks if !reply.get(id).exists(check(key, _)) do
        val shown = key match { case Answer.Num(x, t) => s"$x (tol $t)"; case Answer.Str(v) => v; case Answer.Ints(vs) => vs.mkString(" ") }
        println(s"  wrong: $id answered '${reply.getOrElse(id, "(none)").take(60)}', key $shown")
      for (area, rs) <- rows.groupBy(_._1).toList.sortBy(_._1) do
        println(f"  $area%-12s ${rs.count(_._3)}/${rs.size}  " + (1 to 3).map(l => s"L$l ${rs.count(x => x._2 == l && x._3)}/${rs.count(_._2 == l)}").mkString("  "))
    case _ => println("usage: gen --seed S --per N [--levels 1,2,3] | prompts tasks.jsonl | check tasks.jsonl answers.jsonl")

/** the string value of the first `"name":"…"` in a JSON line, unescaped — a scan (a regex over a long reply overflows the stack) */
def field(json: String, name: String): String =
  val key = s""""$name":""""
  val at = json.indexOf(key)
  if at < 0 then ""
  else
    val b = new StringBuilder; var i = at + key.length
    while i < json.length && json(i) != '"' do
      if json(i) == '\\' && i + 1 < json.length then
        json(i + 1) match
          case 'n' => b += '\n'; i += 2
          case 't' => b += '\t'; i += 2
          case 'u' => b += Integer.parseInt(json.substring(i + 2, i + 6), 16).toChar; i += 6
          case c => b += c; i += 2
      else { b += json(i); i += 1 }
    b.toString
