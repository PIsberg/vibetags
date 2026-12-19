package com.sm

typealias Handler<T> = (T) -> Unit
typealias Alias = Handler<String>
@JvmInline value class OfInt(val n: Int)
@JvmInline value class OfNullable(val n: Int?)
@JvmInline value class OfValue(val n: OfInt)
@JvmInline value class OfGeneric<T : Any>(val n: T)
@JvmInline value class OfList(val n: List<Animal>)
class Inv<T>; class Out<out T>; class In<in T>; class Two<in A, out B>

abstract class Types<T, U : Animal> {
    abstract fun primitives(a: Byte, b: Short, c: Int, d: Long, e: Char, f: Boolean, g: Float, h: Double): Int
    abstract fun nullable(a: Byte?, b: Short?, c: Int?, d: Long?, e: Char?, f: Boolean?, g: Float?, h: Double?): Int?
    abstract fun boxedInside(a: List<Int>, b: Map<Long, Char?>, c: Out<Byte>): List<Int>
    abstract fun arrays(a: ByteArray, b: ShortArray, c: IntArray, d: LongArray, e: CharArray, f: BooleanArray, g: FloatArray, h: DoubleArray?)
    abstract fun objectArrays(a: Array<String>, b: Array<Int?>, c: Array<out Animal>, d: Array<in Dog>, e: Array<*>, f: Array<IntArray>, g: Array<Array<List<Animal>>>, h: Array<T>): Array<U>
    abstract fun mapped(a: Any, b: Any?, c: String, d: CharSequence, e: Number, f: Throwable, g: Comparable<Dog>, h: Enum<*>, i: Annotation, j: Cloneable, k: Nothing?)
    abstract fun collections(a: Iterable<Animal>, b: MutableIterable<Animal>, c: Iterator<Animal>, d: Collection<Animal>, e: MutableCollection<Animal>, f: MutableList<Animal>, g: Set<Animal>, h: MutableSet<Animal>, i: Map<Animal, Animal>, j: MutableMap<Animal, Animal>, k: Map.Entry<Animal, Animal>, l: MutableMap.MutableEntry<Animal, Animal>, m: ListIterator<Animal>)
    abstract fun declaredVariance(a: Inv<Animal>, b: Out<Animal>, c: In<Animal>, d: Two<Animal, Animal>, e: Out<Dog>, f: In<Dog>, g: Out<Any>, h: Out<Marker>, i: Out<Level>, j: Out<Solo>): Out<Animal>
    abstract fun useVariance(a: Inv<out Animal>, b: Inv<in Animal>, c: Inv<*>, d: Out<*>, e: Out<out Animal>, f: Inv<out Dog>, g: Inv<in Dog>, h: In<*>): Inv<out Animal>
    abstract fun nestedVariance(a: Out<Out<Animal>>, b: In<In<Animal>>, c: Out<In<Dog>>, d: Inv<Out<Animal>>, e: Out<Array<Animal>>, f: Out<Inv<Out<Animal>>>)
    abstract fun functions(a: () -> Unit, b: (Animal) -> Animal, c: (Animal, Int) -> Dog?, d: String.(Int) -> Unit, e: ((Animal) -> Unit) -> Unit, f: (() -> Unit)?, g: Function<Animal>): (Animal) -> Animal
    abstract fun suspending(a: suspend () -> Unit, b: suspend (Animal) -> Animal, c: suspend Animal.(Int) -> Dog, d: suspend () -> List<Animal>): suspend (Int) -> Unit
    abstract fun aliases(a: Alias, b: Handler<Animal>, c: Handler<Int>?, d: List<Alias>): Alias
    abstract fun results(a: Result<Animal>, b: Result<Animal>?, c: List<Result<Animal>>): Result<Animal>
    abstract fun variables(a: T, b: T?, c: U, d: List<T>, e: List<U>, f: Map<T, U>): T
    abstract fun <V : T> ownVariables(a: V, b: Out<V>, c: (V) -> V): V
    abstract fun units(a: Unit, b: Out<Unit>, c: Unit?): Unit
    abstract fun unitOrNull(): Unit?
    abstract fun never(): Nothing
    abstract fun missing(a: Missing, b: List<Missing>, c: Out<Missing?>): Missing
    abstract fun nestedNames(a: Outer.Port, b: List<Tree.Leaf>, c: java.util.Locale, d: List<java.util.Locale>)
    @JvmName("values") fun values(a: OfInt, b: OfNullable, c: OfValue, d: OfGeneric<String>, e: OfList, f: OfInt?, g: List<OfInt>, h: Array<OfInt>, i: UInt, j: kotlin.time.Duration): OfInt = a
    abstract fun suppressed(a: @JvmSuppressWildcards Out<Animal>, b: Out<@JvmSuppressWildcards Out<Animal>>, c: @JvmSuppressWildcards(false) Out<Animal>, d: @JvmSuppressWildcards Out<@JvmSuppressWildcards(false) Out<Animal>>, e: @JvmSuppressWildcards (Animal) -> Animal, f: @JvmSuppressWildcards Inv<*>, g: @JvmSuppressWildcards suspend (Animal) -> Animal)
    abstract fun forced(a: Out<@JvmWildcard Dog>, b: In<@JvmWildcard Dog>, c: Inv<@JvmWildcard Dog>, d: @JvmSuppressWildcards In<@JvmWildcard Dog>, e: @JvmSuppressWildcards Out<@JvmWildcard Animal>, f: Inv<in @JvmWildcard Dog>): Out<@JvmWildcard Dog>
    @JvmSuppressWildcards abstract fun onFunction(a: Out<Animal>, b: In<Animal>, c: (Animal) -> Animal, d: Inv<*>, e: suspend () -> Unit)
    @JvmSuppressWildcards(suppress = false) abstract fun offOnFunction(a: Out<Animal>)
    @JvmOverloads fun defaults(a: Out<Animal>, b: Int = 1, c: T? = null): Out<Animal>? = null
    val field: Out<Animal>? = null
    var mutable: (Animal) -> Unit = {}
    val array: Array<out Animal> = arrayOf()
    val value: OfInt? = null
}
