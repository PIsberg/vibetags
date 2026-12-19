package com.sm

import se.deversity.vibetags.annotations.AILoadBearing
import se.deversity.vibetags.annotations.AILocked

typealias Pair2<A, B> = Two<A, B>
typealias Swapped<A, B> = Pair2<B, A>
typealias Row<T> = Array<T>
typealias Outs<T> = Inv<out T>
typealias MaybeInt = Int?
typealias MaybeAlias = MaybeInt
typealias Plain = Animal
@JvmInline value class OfBound<T : Animal>(val n: T)
@JvmInline value class OfLoose<T>(val n: T)
@JvmInline value class OfGenericList<T>(val n: List<T>)
@JvmInline value class OfText(val n: String)
@JvmInline value class OfDeepText(val n: OfText)
@JvmInline value class OfDeepNullable(val n: OfInt?)
@JvmInline value class OfAliased(val n: MaybeInt)

/** Shapes whose JVM signature follows from more than one rule, for StubModelTest's comparison with kotlinc. */
abstract class Signatures<T> {
    abstract fun any(a: In<Any>, b: In<Any?>, c: (Any) -> Unit, d: Comparable<Any>, e: Two<Any, Any>)
    abstract fun nothing(a: In<Nothing>, b: Out<Nothing>, c: Inv<Nothing>, d: (Nothing) -> Unit, e: Out<Nothing?>)
    abstract fun conflicting(a: Out<out Dog>, b: In<in Dog>, c: Out<out Animal>)
    abstract fun rows(a: Array<List<Animal>>, b: Array<out List<Animal>>, c: Array<Out<Out<Animal>>>, d: List<Array<List<Animal>>>, e: Array<(Animal) -> Animal>, f: Array<In<Animal>>, g: Array<Inv<Out<Animal>>>)
    abstract fun invariants(a: Inv<In<Animal>>, b: Inv<In<Out<Animal>>>, c: Inv<(Animal) -> Animal>, d: MutableList<Out<Animal>>, e: Map<Inv<Out<Animal>>, Out<Animal>>, f: Inv<Inv<Out<Animal>>>, g: Inv<In<Inv<Out<Animal>>>>, h: In<Inv<Out<Animal>>>, i: Inv<out Out<Animal>>, j: Inv<in Out<Animal>>)
    abstract fun precise(a: Out<Out<Dog>>, b: Out<Inv<Animal>>, c: Out<Inv<*>>, d: Out<Inv<out Dog>>, e: Out<Inv<out Animal>>, f: Out<In<Any>>, g: Out<List<String>>, h: Out<Pair<String, Animal>>, i: Out<Array<Animal>>, j: Out<Array<out Animal>>, k: Out<(Dog) -> Dog>, l: Out<T>, m: Out<Result<Dog>>, n: Out<IntArray>, o: Out<OfInt>, p: Out<Inv<in Any>>)
    abstract fun aliases(a: Swapped<Dog, Animal>, b: Row<Animal>, c: Row<out Animal>, d: Outs<Animal>, e: Outs<Dog>, f: MaybeInt, g: MaybeAlias, h: Handler<Handler<Animal>>, i: Handler<*>, j: Out<Handler<T>>, k: Plain, l: Out<Plain>, m: Outs<out Animal>, n: Pair2<Plain, T>, o: Row<Handler<Animal>>)
    @JvmName("values") fun values(a: OfBound<Dog>, b: OfLoose<String>, c: OfLoose<String>?, d: OfGenericList<Animal>, e: OfText?, f: OfDeepText?, g: OfDeepNullable, h: OfDeepNullable?, i: OfAliased, j: OfAliased?, k: OfBound<Dog>?, l: OfGeneric<String>?, m: OfValue?, n: OfNullable?, o: OfList?, p: UInt?, q: OfGenericList<Animal>?) {}
    @JvmName("quietValues") @JvmSuppressWildcards fun quietValues(a: OfList, b: Out<OfList>, c: OfGenericList<Animal>) {}
    abstract fun always(a: @JvmSuppressWildcards(false) Out<Dog>, b: @JvmSuppressWildcards(false) Inv<Out<Dog>>, c: Inv<@JvmSuppressWildcards(false) Out<Dog>>, d: Out<@JvmWildcard Out<Dog>>, e: Inv<Out<@JvmWildcard Dog>>, f: @JvmSuppressWildcards(false) In<Any>)
    @JvmSuppressWildcards(suppress = false) abstract fun alwaysOnFunction(a: Out<Dog>, b: Inv<Out<Dog>>, c: (Any) -> Dog, d: suspend () -> Dog)
    abstract fun suspending(a: suspend () -> Any?, b: suspend (Any) -> Out<Animal>, c: Inv<suspend (Animal) -> Animal>, d: Out<suspend () -> Unit>, e: (suspend () -> Unit)?)
    abstract fun results(a: Result<*>, b: Out<Result<Animal>?>, c: Inv<Result<Animal>>)
    abstract fun <V : Dog> bounded(a: Out<V>, b: V?, c: Array<out V>, vararg d: Out<Animal>)
    abstract fun Out<Animal>.receiver(a: Out<Animal>)
    abstract suspend fun suspends(a: Out<Animal>): Out<Animal>
    abstract suspend fun suspendsToAny(): Any?
    abstract suspend fun suspendsToUnit()
    abstract suspend fun suspendsToNothing(): Nothing
    abstract suspend fun suspendsToInt(): Int?
    @JvmSuppressWildcards abstract suspend fun suspendsQuietly(a: Out<Animal>): Out<Animal>
    @JvmSuppressWildcards(false) abstract suspend fun suspendsLoudly(a: Out<Dog>): Out<Dog>
    abstract suspend fun suspendsAnnotated(): @JvmSuppressWildcards Out<Animal>
    abstract fun nothings(a: () -> Nothing, b: suspend () -> Nothing, c: (Nothing?) -> Unit, d: suspend (Nothing) -> Unit, e: Two<Nothing, Animal>, g: Out<Inv<Nothing>>, h: Inv<out Nothing>)
    abstract fun annotatedArrays(a: Array<@JvmSuppressWildcards Out<Animal>>, b: Array<out @JvmSuppressWildcards Out<Animal>>, c: @JvmSuppressWildcards Array<out Out<Animal>>, d: Array<@JvmWildcard Dog>, e: Array<Out<@JvmWildcard Dog>>)
    abstract fun entries(a: Map.Entry<String, Animal>, b: Map<String, Map<String, Animal>>, c: Out<Level>, d: Out<Comparable<Dog>>)
}

@JvmSuppressWildcards(suppress = false)
abstract class AllWildcards { abstract fun take(a: Out<Dog>); var property: Out<Dog>? = null }

@JvmSuppressWildcards
abstract class NoWildcards {
    abstract fun take(a: Out<Animal>)
    @JvmSuppressWildcards(false) abstract fun loud(a: Out<Animal>)
    var property: Out<Animal>? = null
    abstract class Nested { abstract fun inherited(a: Out<Animal>) }
}

abstract class Accessors {
    @JvmSuppressWildcards var onProperty: Out<Animal>? = null
    var onType: @JvmSuppressWildcards Out<Animal>? = null
    @JvmSuppressWildcards val Out<Animal>.onReceiver: Int get() = 1
}

abstract class Results {
    @AILocked(reason = "member returns Result") abstract fun load(): Result<Animal>
    @AILocked(reason = "suspend member") abstract suspend fun loadLater(): Result<Animal>
    abstract fun loadNullable(): Result<Animal>?
    @get:AILocked(reason = "getter") @set:AILocked(reason = "setter") abstract var last: Result<Animal>
    @JvmName("named") @AILocked(reason = "named") fun renamed(): Result<Animal> = TODO()
}
@AILocked(reason = "top level returns Result") fun topLevelResult(): Result<Animal> = TODO()
@AILocked(reason = "top level suspend") suspend fun topLevelResultLater(): Result<Animal> = TODO()
class WrittenAccessors {
    @get:AILocked(reason = "private, no method") private val plain: Int = 1
    @get:AILocked(reason = "private getter") private val written: Int get() = 1
    @get:AILocked(reason = "private delegated getter") private val delegated: Int by lazy { 1 }
    var bare: Int = 1
        @AILocked(reason = "private set, no method") private set
    var body: Int = 1
        @AILocked(reason = "private setter") private set(@AILoadBearing(invariant = "its parameter") v) { field = v }
    fun use() = plain + written + delegated
}
@get:AILocked(reason = "private top level getter") private val topLevelWritten: Int get() = 1
interface HasPrivate {
    @get:AILocked(reason = "private in an interface") private val secret: Int get() = 1
    @AILocked(reason = "private function in an interface") private fun hidden() = 1
    fun use() = secret + hidden()
}
