import se.deversity.vibetags.annotations.AILocked

@AILocked(reason = "no package") fun unpackaged(a: InRoot) {}
@AILocked(reason = "class in no package") class InRoot { class Nested }
