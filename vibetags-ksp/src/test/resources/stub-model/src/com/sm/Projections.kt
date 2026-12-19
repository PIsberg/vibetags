package com.sm

/** A projection written where the parameter already has that variance: no wildcard where none is declared. */
abstract class Projections {
    @JvmSuppressWildcards abstract fun quiet(a: Out<out Animal>, b: In<in Dog>, c: Inv<out Animal>)
    abstract fun result(a: Inv<Out<out Animal>>): Out<out Animal>
}

@JvmInline value class OfIn<T>(val n: In<T>)
@JvmInline value class OfOut<T>(val n: Out<T>)

@JvmInline value class OfInv<T>(val n: Inv<T>)
@JvmInline value class OfInInv<T>(val n: In<Inv<T>>)
@JvmInline value class OfInvOut<T>(val n: Inv<out T>)
@JvmInline value class OfInBox<T>(val n: Inv<OfInv<T>>)
@JvmInline value class OfAnimals<T : Animal>(val n: Inv<T>)
@JvmInline value class OfSelf<T : Comparable<T>>(val n: Inv<T>)
@JvmInline value class OfWrapped<T : Animal>(val n: OfInv<T>)
typealias AliasOfInv<T> = OfInv<T>
typealias AliasInv<T> = Inv<T>

/** A projection on a value class is gone from what the class unwraps to, and a star is the bound (#1355). */
abstract class UnwrappedProjections {
    @JvmName("conflicting") fun conflicting(a: OfIn<out Animal>, b: OfOut<in Animal>, c: OfIn<out Any>, d: OfOut<in Dog>) {}
    @JvmName("agreeing") fun agreeing(a: OfIn<in Dog>, b: OfOut<out Animal>) {}
    @JvmName("invariant") fun invariant(a: OfInv<out Animal>, b: OfInv<in Dog>, c: OfInInv<out Animal>, d: OfInBox<out Animal>) {}
    @JvmName("ownProjection") fun ownProjection(a: OfInvOut<in Animal>, b: OfInvOut<out Animal>) {}
    @JvmName("star") fun star(a: OfIn<*>, b: OfOut<*>, c: OfInv<*>, d: OfInInv<*>) {}
    @JvmName("bounded") fun bounded(a: OfAnimals<*>, b: OfAnimals<in Dog>, c: OfSelf<*>, d: OfWrapped<*>) {}
    @JvmName("inside") fun inside(a: OfIn<out Out<Animal>>, b: OfOut<in Inv<Out<Animal>>>) {}
    @JvmName("suppressed") @JvmSuppressWildcards fun suppressed(a: OfIn<out Animal>, b: OfOut<in Animal>) {}
    @JvmName("forced") @JvmSuppressWildcards(false) fun forced(a: OfIn<out Dog>, b: OfOut<in Dog>, c: OfInv<out Animal>) {}
    @JvmName("alias") fun alias(a: AliasOfInv<out Animal>, b: AliasInv<out Animal>, c: AliasInv<*>, d: AliasOfInv<*>) {}
    @JvmName("kept") fun kept(a: Inv<OfInv<out Animal>>, b: Inv<OfInv<*>>) {}
}
@JvmInline value class OfArr<T>(val n: Array<T>)
@JvmInline value class OfArrArr<T>(val n: Array<Array<T>>)
@JvmInline value class OfAnimalArr<T : Animal>(val n: Array<T>)
@JvmInline value class OfSelfArr<T : Comparable<T>>(val n: Array<T>)
@JvmInline value class OfAliasArr<T>(val n: AliasArr<T>)
@JvmInline value class OfInvArr<T>(val n: Inv<Array<T>>)
@JvmInline value class OfArrInv<T>(val n: Array<Inv<T>>)
typealias AliasArr<T> = Array<T>

/** The array a value class holds is erased to its parameter's bound; an array inside an argument is not (#1355). */
abstract class UnwrappedArrays {
    @JvmName("erased") fun erased(a: OfArr<Dog>, b: OfArr<out Animal>, c: OfArr<in Dog>, d: OfArr<*>, e: OfArrArr<Dog>, f: OfAliasArr<Dog>) {}
    @JvmName("toTheBound") fun toTheBound(a: OfAnimalArr<Dog>, b: OfAnimalArr<*>, c: OfSelfArr<String>) {}
    @JvmName("notErased") fun notErased(a: OfInvArr<Dog>, b: OfArrInv<out Animal>, c: AliasArr<Dog>, d: Array<Array<Dog>>) {}
    @JvmName("ownParameter") fun <T> ownParameter(a: Array<T>, b: OfArr<T>, c: Array<Array<T>>) {}
}
