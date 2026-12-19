package com.sm

/** A projection written where the parameter already has that variance: no wildcard where none is declared. */
abstract class Projections {
    @JvmSuppressWildcards abstract fun quiet(a: Out<out Animal>, b: In<in Dog>, c: Inv<out Animal>)
    abstract fun result(a: Inv<Out<out Animal>>): Out<out Animal>
}

@JvmInline value class OfIn<T>(val n: In<T>)
@JvmInline value class OfOut<T>(val n: Out<T>)

/** kotlinc writes In<? super Animal> for the first parameter; the recording has what the model says (#1355). */
abstract class ConflictingProjections {
    @JvmName("projected") fun projected(a: OfIn<out Animal>, b: OfOut<in Dog>, c: OfIn<in Dog>, d: OfOut<out Animal>) {}
}
