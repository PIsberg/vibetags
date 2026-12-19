package com.sm

import se.deversity.vibetags.annotations.AIInputSanitized
import se.deversity.vibetags.annotations.AILoadBearing
import se.deversity.vibetags.annotations.AILocked
import java.io.Serializable

@AILocked(reason = "marker") interface Marker
interface Both<T> : Marker, Comparable<T>
@AILocked(reason = "annotation") annotation class Note(val value: String)
@AILocked(reason = "enum") enum class Level(val n: Int) : Marker {
    @AILocked(reason = "entry") LOW(1),
    @AILoadBearing(invariant = "entry with a body") HIGH(2) {
        override fun weight(): Int = 2
    };
    @AILocked(reason = "enum fun") open fun weight(): Int = 1
    companion object { @AILocked(reason = "enum companion") val first: Level = LOW }
}
@AILocked(reason = "object") object Solo : Animal(), Serializable
@AILocked(reason = "data object") data object Nothingness
@AILocked(reason = "sealed") sealed class Tree { class Leaf : Tree(); data class Node(val l: Tree, val r: Tree) : Tree() }
@AILocked(reason = "sealed interface") sealed interface Closed
@AILocked(reason = "private class") private class Hidden : Closed
@AILocked(reason = "internal class") internal open class Inside
@AILocked(reason = "unresolved") class Broken : Missing(), Marker, AlsoMissing<String>
@AILocked(reason = "generic super") abstract class Generic<T, out R : Animal> : Both<List<T>>, (Int) -> R

@AILocked(reason = "constructors")
open class Made
    @AILocked(reason = "primary") @JvmOverloads protected constructor(
        @AILoadBearing(invariant = "one") val one: Int = 1,
        @AILoadBearing(invariant = "two") two: String = "",
        vararg val rest: Animal,
    ) {
    @AILocked(reason = "secondary") constructor(@AILoadBearing(invariant = "s") one: Double) : this(1)
    @AILocked(reason = "private secondary") private constructor(one: Long) : this(2)
    @AILocked(reason = "takes a value class") constructor(one: Uid) : this(3)
}
@OptIn(ExperimentalStdlibApi::class)
class MadeBoxed {
    @AILocked(reason = "exposed constructor") @JvmExposeBoxed constructor(@AILoadBearing(invariant = "boxed") one: Uid)
}
@AILocked(reason = "data")
data class Copied(
    @AILoadBearing(invariant = "copied") val a: Int,
    @AILocked(reason = "field only") val b: List<Animal>,
    @AILoadBearing(invariant = "private copied") private val c: String = "",
)
@JvmInline @AILocked(reason = "value class") value class Amount @AILocked(reason = "its constructor") constructor(val n: Int) {
    @AILocked(reason = "its secondary") constructor(s: String) : this(1)
}
class NoConstructor
abstract class Outer {
    @AILocked(reason = "nested") protected class Nested { class Deep { @AILocked(reason = "deep") val v: Int = 1 } }
    @AILocked(reason = "nested object") object Inside
    @AILocked(reason = "nested interface") interface Port { fun use() {} }
}
@JvmSuppressWildcards class Quiet(@AILoadBearing(invariant = "quiet") val a: List<Animal>) {
    @AILocked(reason = "inherits suppression") fun f(a: List<Animal>) {}
    class Nested { @AILocked(reason = "inherits it twice") fun f(a: List<Animal>) {} }
    @JvmSuppressWildcards(false) class Loud { @AILocked(reason = "turned off") fun f(a: List<Animal>, b: @JvmSuppressWildcards List<Animal>) {} }
}
