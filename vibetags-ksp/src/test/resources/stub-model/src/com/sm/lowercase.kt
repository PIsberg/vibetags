@file:JvmName("Renamed")
package com.sm

import se.deversity.vibetags.annotations.AIInputSanitized
import se.deversity.vibetags.annotations.AILoadBearing
import se.deversity.vibetags.annotations.AILocked

@AILocked(reason = "simple") fun simple() {}
@AILocked(reason = "extension") fun <T : Animal> List<T>.extended(a: T, vararg rest: T): T = a
@AILocked(reason = "suspending") suspend fun suspending(a: Int, vararg rest: String): List<Animal> = emptyList()
@AILocked(reason = "suspending Unit") suspend fun suspendingUnit() {}
@AILocked(reason = "reified") inline fun <reified T> reified(a: Any): Boolean = a is T
@AILocked(reason = "inline, not reified") inline fun <T> inlined(a: T, f: (T) -> Unit) = f(a)
@AILocked(reason = "top-level returns a value class") fun uid(): Uid = Uid("a")
@AILocked(reason = "top-level takes one") fun takesUid(uid: Uid) {}
@AILocked(reason = "JvmOverloads") @JvmOverloads fun String.overloaded(@AILoadBearing(invariant = "first") a: Int, b: Int = 1, c: String, d: List<Animal> = emptyList()) {}
@AILocked(reason = "result") fun result(a: Result<Int>): Result<Int> = a

open class Functions<A : Animal>(val a: A) {
    @AILocked(reason = "public") open fun public(a: A, @AILoadBearing(invariant = "p") b: Int): A = a
    @AILocked(reason = "internal") internal fun internal() {}
    @AILocked(reason = "protected") protected fun protected() {}
    @AILocked(reason = "private") private fun private() {}
    @AILocked(reason = "shadowed type parameter") fun <A> shadow(a: A): A = a
    @AILocked(reason = "synchronized") @Synchronized fun synchronized() {}
    @AILocked(reason = "JvmName") @JvmName("javaName") fun kotlinName() {}
    @AILocked(reason = "returns a value class") fun returnsUid(): Uid = Uid("a")
    @AILocked(reason = "takes a nullable one") fun takesUid(a: Uid?) {}
    @AILocked(reason = "extension on one") fun Uid.onUid() {}
    @AILoadBearing(invariant = "dropped with its function") fun dropped(@AILoadBearing(invariant = "p") a: Uid) {}
    @JvmName("kept") @AILocked(reason = "renamed, so kept") fun renamedUid(a: Uid) {}
    @AILocked(reason = "unnamed lambda parameter") fun lambda(f: (Int, Uid) -> Unit) {}
    inner class Inner { @AILocked(reason = "outer type parameter") fun outer(a: A): A = a }
    class Nested<A> { @AILocked(reason = "own type parameter") fun own(a: A): Nested<A> = this }
    companion object {
        @JvmStatic @AILocked(reason = "static") fun static(a: Int): Int = a
        @JvmStatic @JvmOverloads @AILocked(reason = "static overloads") fun defaults(a: Int = 1) {}
        @AILocked(reason = "companion only") fun companionOnly() {}
        @JvmStatic @AILocked(reason = "private static") private fun hidden() {}
    }
}

class Overrides : Functions<Dog>(Dog()) {
    @AILocked(reason = "override") override fun public(a: Dog, b: Int): Dog = a
}

interface Calls {
    @AILocked(reason = "abstract") fun needed(a: List<Animal>): List<Animal>
    @AILocked(reason = "default") fun given(a: List<Animal>, vararg b: Int): Calls = this
    @AILocked(reason = "generic default") fun <T> generic(a: T): T = a
    @AILocked(reason = "suspending default") suspend fun waits(a: Int) {}
}

abstract class CallsImpl : Calls {
    override fun given(a: List<Animal>, vararg b: Int): Calls = this
}
class CallsLeaf : CallsImpl() {
    override fun needed(a: List<Animal>): List<Animal> = a
    override fun given(a: List<Animal>, vararg b: Int): Calls = this
}

@OptIn(ExperimentalStdlibApi::class)
@JvmExposeBoxed
class Exposed {
    @AILocked(reason = "exposed by its class") fun take(a: Uid): Uid = a
    @JvmExposeBoxed("named") @AILocked(reason = "exposed by name") fun other(a: Uid) {}
}
