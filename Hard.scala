//> using scala 3.3.8
// A HARDER SET (SPRINT L1 of okay-weft SPEC 17.12): tasks where the first reading is often wrong and the task has a
// STRUCTURE a model of it would hold (a graph, a precedence order, statements about each other, a rate that changes). Exact
// keys by simulation or exhaustive search, as Gen; the same format: `gen --set hard`.
import scala.util.Random

object HardGen:
  type G = (Random, Int) => Task
  private def pick[A](r: Random, xs: Seq[A]): A = xs(r.nextInt(xs.size))
  private def fmt(d: Double): String = if d == d.toLong then d.toLong.toString else BigDecimal(d).setScale(3, BigDecimal.RoundingMode.HALF_UP).toString

  /** a bridge circuit (not series-parallel): nodal analysis is the way; R1 A-B, R2 A-C, R3 B-D, R4 C-D, R5 B-C */
  val bridge: G = (r, lv) =>
    var out: Task | Null = null
    while out == null do
      val rs = Vector.fill(5)(pick(r, Seq(10.0, 20.0, 30.0, 40.0, 50.0, 60.0, 80.0, 100.0)))
      val v = pick(r, Seq(6.0, 12.0, 24.0))
      val Vector(r1, r2, r3, r4, r5) = rs
      // KCL at B: (v-vb)/r1 = vb/r3 + (vb-vc)/r5 ; at C: (v-vc)/r2 + (vb-vc)/r5 = vc/r4
      val a11 = 1 / r1 + 1 / r3 + 1 / r5; val a12 = -1 / r5; val b1 = v / r1
      val a21 = -1 / r5; val a22 = 1 / r2 + 1 / r4 + 1 / r5; val b2 = v / r2
      val det = a11 * a22 - a12 * a21
      val vb = (b1 * a22 - a12 * b2) / det; val vc = (a11 * b2 - a21 * b1) / det
      val i5 = (vb - vc) / r5; val itot = (v - vb) / r1 + (v - vc) / r2
      if math.abs(i5) > 0.005 then
        val (ask, ans) = lv match
          case 1 => ("What is the total current drawn from the source, in amperes?", itot)
          case 2 => ("What current flows through R5 (in amperes, take the magnitude)?", math.abs(i5))
          case _ => ("What power is dissipated in R5, in watts?", i5 * i5 * r5)
        out = Task("", "bridge", lv, s"A source of ${fmt(v)} V is connected between nodes A (+) and D (0 V). Resistors: R1 = ${fmt(r1)} ohm between A and B, " +
          s"R2 = ${fmt(r2)} ohm between A and C, R3 = ${fmt(r3)} ohm between B and D, R4 = ${fmt(r4)} ohm between C and D, and R5 = ${fmt(r5)} ohm between B and C. " +
          s"$ask Answer with the number (2% tolerance).", Answer.Num(ans, 0.02))
    out.nn

  /** the least finish time of n tasks with durations and precedence on two workers (every order and assignment tried) */
  val schedule: G = (r, lv) =>
    val n = 4 + lv
    val dur = Vector.fill(n)(1 + r.nextInt(8))
    val pred: Vector[List[Int]] = Vector.tabulate(n)(i => (0 until i).filter(_ => r.nextInt(3) == 0).toList.take(2))
    val names = ('A' to 'Z').take(n).toVector
    var best = Int.MaxValue
    for perm <- (0 until n).permutations if perm.indices.forall(k => pred(perm(k)).forall(p => perm.indexOf(p) < k)) do
      for mask <- 0 until (1 << n) do
        val free = Array(0, 0); val fin = Array.fill(n)(0)
        for t <- perm do
          val w = (mask >> t) & 1
          val start = math.max(free(w), pred(t).map(fin).maxOption.getOrElse(0))
          fin(t) = start + dur(t); free(w) = fin(t)
        best = math.min(best, fin.max)
    val items = (0 until n).map(i => s"${names(i)} takes ${dur(i)} h" +
      (if pred(i).isEmpty then "" else s" and can start only after ${pred(i).map(names).mkString(" and ")} finish" + (if pred(i).size > 1 then "" else "es"))).mkString("; ")
    Task("", "schedule", lv, s"Two workers (identical, each does one task at a time, a task is not interrupted) must do $n tasks: $items. " +
      "What is the least number of hours until all tasks are finished? Answer with the number only.", Answer.Num(best.toDouble, 0.0))

  /** paths on a grid with blocked cells; L3: at most T turns */
  val paths: G = (r, lv) =>
    val n = 4 + lv + (if lv == 3 then 1 else 0)
    var blocked = Set.empty[(Int, Int)]
    val k = 2 + lv
    while blocked.size < k do
      val c = (r.nextInt(n), r.nextInt(n)); if c != (0, 0) && c != (n - 1, n - 1) then blocked += c
    val maxTurns = 2 + r.nextInt(2)
    // state: (row, col, last move 0=none 1=right 2=down, turns)
    val memo = scala.collection.mutable.Map.empty[(Int, Int, Int, Int), Long]
    def go(i: Int, j: Int, d: Int, t: Int): Long =
      if i >= n || j >= n || blocked((i, j)) || (lv == 3 && t > maxTurns) then 0L
      else if i == n - 1 && j == n - 1 then 1L
      else memo.getOrElseUpdate((i, j, d, t), go(i, j + 1, 1, if d == 2 then t + 1 else t) + go(i + 1, j, 2, if d == 1 then t + 1 else t))
    val cnt = go(0, 0, 0, 0)
    val cells = blocked.toList.sorted.map((i, j) => s"($i,$j)").mkString(", ")
    val extra = if lv == 3 then s" The path may change direction (right to down or down to right) at most $maxTurns times." else ""
    Task("", "paths", lv, s"A $n x $n grid has rows and columns numbered from 0. A token starts at (0,0) and must reach (${n - 1},${n - 1}), moving one step right " +
      s"or one step down each time. The cells $cells are blocked.$extra How many different paths are there? Answer with the number only.", Answer.Num(cnt.toDouble, 0.0))

  /** knights always tell the truth, knaves always lie; the statements fix exactly one assignment; how many knaves? */
  val knights: G = (r, lv) =>
    val n = 3 + lv
    val names = ('A' to 'Z').take(n).toVector
    var out: Task | Null = null
    var tries = 0
    while out == null && tries < 200000 do
      tries += 1
      sealed trait S; case class About(j: Int, knight: Boolean) extends S; case class Count(k: Int) extends S   // Count: exactly k of us are knights
      def holds(s: S, a: Vector[Boolean]): Boolean = s match
        case About(j, kn) => a(j) == kn
        case Count(k) => a.count(identity) == k
      val truth = Vector.fill(n)(r.nextBoolean())
      // two statements each: all true if the speaker is a knight, all false if a knave
      val stmts: Vector[List[S]] = (0 until n).toVector.map { i =>
        List.fill(2) {
          var s: S = null
          while s == null do
            val c: S = if r.nextInt(3) == 0 then Count(r.nextInt(n + 1)) else About(r.nextInt(n), r.nextBoolean())
            c match
              case About(j, _) if j == i => ()
              case _ => if holds(c, truth) == truth(i) then s = c
          s
        }
      }
      val consistent = (0 until (1 << n)).map(m => Vector.tabulate(n)(i => ((m >> i) & 1) == 1))
        .filter(a => (0 until n).forall(i => stmts(i).forall(st => holds(st, a) == a(i))))
      if consistent.size == 1 then
        def say(i: Int, st: S) = st match
          case About(j, kn) => s"\"${names(j)} is a ${if kn then "knight" else "knave"}\""
          case Count(k) => s"\"Exactly $k of the $n of us are knights\""
        val text = (0 until n).map(i => s"${names(i)} says: ${say(i, stmts(i)(0))} and also: ${say(i, stmts(i)(1))}.").mkString(" ")
        out = Task("", "knights", lv, s"On an island each of $n people (${names.mkString(", ")}) is either a knight, who always tells the truth, or a knave, " +
          s"who always lies (every statement of a knave is false). $text How many of them are knaves? Answer with the number only.", Answer.Num(truth.count(!_).toDouble, 0.0))
    out.nn

  /** a loan with monthly payments, a rate that changes, an extra payment: the balance after some months */
  val loan: G = (r, lv) =>
    val p = pick(r, Seq(10000.0, 20000.0, 50000.0)); val r1 = pick(r, Seq(0.06, 0.08, 0.10)); val pay = pick(r, Seq(300.0, 500.0, 800.0)) + (if p > 20000 then 400 else 0)
    val m = 12 + 6 * lv; val change = 4 + r.nextInt(4); val r2 = r1 + pick(r, Seq(0.02, -0.02, 0.03))
    val extraAt = 3 + r.nextInt(3); val extra = pick(r, Seq(1000.0, 2000.0))
    var bal = p
    for k <- 1 to m do
      val rate = if lv >= 2 && k > change then r2 else r1
      bal = bal * (1 + rate / 12) - pay
      if lv == 3 && k == extraAt then bal -= extra
    val pct = (x: Double) => s"${BigDecimal(x * 100).setScale(0, BigDecimal.RoundingMode.HALF_UP)}%"
    val rateTxt = if lv >= 2 then s" After month $change the annual rate becomes ${pct(r2)} (still compounded monthly, rate/12)." else ""
    val extraTxt = if lv == 3 then s" At the end of month $extraAt, after that month's payment, an extra payment of ${fmt(extra)} is made." else ""
    Task("", "loan", lv, s"A loan of ${fmt(p)} has an annual rate of ${pct(r1)}, compounded monthly (rate/12 a month). At the end of each month, interest is added and then a payment of ${fmt(pay)} is made.$rateTxt$extraTxt " +
      s"What is the balance right after the payment of month $m? Answer with the number (1% tolerance).", Answer.Num(bal, 0.01))

  /** a reaction aA + bB -> cC: the mass of the reagent left over, or of the product at a yield and a purity */
  val excess: G = (r, lv) =>
    val a = pick(r, Seq(1, 2, 3)); val b = pick(r, Seq(1, 2)); val c = pick(r, Seq(1, 2))
    val mA = pick(r, Seq(2.016, 12.011, 28.014)); val mB = pick(r, Seq(31.998, 32.06, 70.906)); val mC = (a * mA + b * mB) / c
    val gA = pick(r, Seq(5.0, 10.0, 24.0)); val gB = pick(r, Seq(20.0, 40.0, 90.0))
    val nA = gA / mA; val nB = gB / mB
    val ext = math.min(nA / a, nB / b)
    val leftA = (nA - a * ext) * mA; val leftB = (nB - b * ext) * mB
    val yieldF = pick(r, Seq(0.6, 0.75, 0.8)); val pur = pick(r, Seq(0.9, 0.95))
    val eq = s"$a X + $b Y -> $c Z"
    val base = s"Reaction $eq. Molar masses (g/mol): X ${fmt(mA)}, Y ${fmt(mB)}, Z ${fmt(mC)}. "
    val (ask, v) = lv match
      case 1 => (s"${fmt(gA)} g of X react with ${fmt(gB)} g of Y until one runs out. How many grams of the other reagent are left over?", if leftA > leftB then leftA else leftB)
      case 2 => (s"${fmt(gA)} g of X react with ${fmt(gB)} g of Y until one runs out. How many grams of Z form?", c * ext * mC)
      case _ => (s"${fmt(gA)} g of X (which is only ${(pur * 100).round}% pure: the rest does not react) react with ${fmt(gB)} g of Y until one runs out, and only ${(yieldF * 100).round}% of the theoretical amount of Z is actually obtained. How many grams of Z are obtained?",
        { val nA2 = gA * pur / mA; val e2 = math.min(nA2 / a, nB / b); c * e2 * mC * yieldF })
    Task("", "excess", lv, base + ask + " Answer with the number (2% tolerance).", Answer.Num(v, 0.02))

  val all: Vector[(String, G)] = Vector("bridge" -> bridge, "schedule" -> schedule, "paths" -> paths, "knights" -> knights,
    "loan" -> loan, "excess" -> excess)
