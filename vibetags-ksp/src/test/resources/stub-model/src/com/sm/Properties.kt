package com.sm

import se.deversity.vibetags.annotations.AIInputSanitized
import se.deversity.vibetags.annotations.AILoadBearing
import se.deversity.vibetags.annotations.AILocked

open class Animal
class Dog : Animal()
@JvmInline value class Uid(val raw: String)

@AILocked(reason = "top val") val topVal: Int = 1
@AILocked(reason = "top var") var topVar: String? = null
@AILocked(reason = "top private") private val topPrivate: Int = 1
@AILocked(reason = "top const") const val TOP: String = "t"
@get:AILocked(reason = "top getter") val computedTop: Long get() = 1L
@get:AILocked(reason = "top value-class getter") @set:AILocked(reason = "top value-class setter") var topUid: Uid = Uid("a")
@get:AILocked(reason = "on an extension") @set:AILocked(reason = "on an extension, set") var Animal.tag: String
    get() = ""
    set(v) {}
@get:AILocked(reason = "extension on a value class") val Uid.size: Int get() = 1

abstract class Props(
    @AILocked(reason = "ctor val") val a: Int,
    @AILoadBearing(invariant = "ctor var") var b: List<Animal>,
    @param:AILoadBearing(invariant = "param target") val c: String,
    @field:AILocked(reason = "field target") val d: String,
    @get:AILocked(reason = "get target") val e: String,
    @AILoadBearing(invariant = "private ctor val") private val f: String,
    @AILoadBearing(invariant = "no property") g: String,
    @property:Deprecated("property target") val h: String,
) {
    @AILocked(reason = "val") val plain: Int = 1
    @AILocked(reason = "var") var mutable: Dog? = null
    @AILocked(reason = "lateinit") lateinit var late: String
    @get:AILocked(reason = "delegated getter") val lazily: String by lazy { "x" }
    @delegate:AILocked(reason = "delegate target") val onDelegate: String by lazy { "x" }
    @AILocked(reason = "private") private var hidden: Int = 0
    @AILocked(reason = "protected") protected var guarded: Int = 0
    @AILocked(reason = "internal") internal var inner: Int = 0
    @JvmField @AILocked(reason = "JvmField val") val fieldVal: Int = 0
    @JvmField @AILocked(reason = "JvmField var") var fieldVar: Int = 0
    @set:AILocked(reason = "private setter") @get:AILocked(reason = "its getter") var readOnly: Int = 0
        private set
    @setparam:AILoadBearing(invariant = "setparam") @set:AILocked(reason = "set") var written: String = ""
    var accessors: Int
        @AILocked(reason = "on the getter") get() = 1
        @AILocked(reason = "on the setter") set(@AILoadBearing(invariant = "on the parameter") value) {}
    @get:AILocked(reason = "private getter") private val unseen: Int get() = 1
    val noField: Int get() = 2
    @get:AILocked(reason = "abstract getter") @set:AILocked(reason = "abstract setter") abstract var open: Int
    @get:AILocked(reason = "renamed getter") @get:JvmName("fetch") @set:JvmName("store") var renamed: Int = 0
    @get:AILocked(reason = "value class") @set:AILocked(reason = "value class, set") @setparam:AILoadBearing(invariant = "value class, p") var uid: Uid = Uid("a")
    @get:AILocked(reason = "suppressed") @JvmSuppressWildcards var quiet: List<Animal> = emptyList()
    @set:AILocked(reason = "wildcard") var loud: List<Animal> = emptyList()

    companion object Named {
        @AILocked(reason = "companion val") val hoisted: Int = 1
        @AILocked(reason = "companion const") const val CONST: Int = 1
        @JvmField @AILocked(reason = "companion JvmField") val jvmField: Int = 1
        @JvmStatic @get:AILocked(reason = "static getter") @set:AILocked(reason = "static setter") var static: Int = 1
        @get:AILocked(reason = "not static") val computed: Int get() = 1
    }
}

object Single {
    @AILocked(reason = "object val") val one: Int = 1
    @JvmStatic @get:AILocked(reason = "object JvmStatic") var two: Int = 2
    @AILocked(reason = "object const") const val THREE: Int = 3
}

interface HasProps {
    @get:AILocked(reason = "abstract in an interface") val needed: Int
    @get:AILocked(reason = "default getter") @set:AILocked(reason = "default setter") @setparam:AILoadBearing(invariant = "default p") var given: String
        get() = ""
        set(value) {}
    companion object {
        @AILocked(reason = "interface companion val") val kept: Int = 1
        @AILocked(reason = "interface companion const") const val MOVED: Int = 1
        @JvmStatic @get:AILocked(reason = "interface companion static") val shared: Int get() = 1
    }
}

interface HasFields {
    companion object {
        @JvmField @AILocked(reason = "interface companion JvmField") val movedField: Int = 1
    }
}

@OptIn(ExperimentalStdlibApi::class)
class Boxed {
    @get:JvmExposeBoxed @set:JvmExposeBoxed @get:AILocked(reason = "exposed getter") @set:AILocked(reason = "exposed setter") var one: Uid = Uid("a")
    @get:AILocked(reason = "not exposed") val two: Uid = Uid("a")
}

@JvmInline value class Wrapped(@AILocked(reason = "in a value class") val inside: Long) {
    @get:AILocked(reason = "value class member") @set:AILocked(reason = "value class member, set") var member: Int
        get() = 1
        set(v) {}
}
