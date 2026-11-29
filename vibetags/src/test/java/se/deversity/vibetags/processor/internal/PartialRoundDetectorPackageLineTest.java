package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * How a {@code package-info.java} line that starts with annotations is read as its {@code package}
 * line (#1261). The walk for a missing package reads the declared package from the file, and the
 * single-line form {@code @AIContext(focus = "x") package com.extra;} used to read as the default
 * package. Only leading annotations are skipped: a {@code package} word anywhere else on a line
 * must stay out of reach.
 */
class PartialRoundDetectorPackageLineTest {

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        no annotation                      | package com.extra;                                   | package com.extra;
        one annotation                     | @AIContext package com.extra;                        | package com.extra;
        a qualified annotation             | @a.b.AIContext package com.extra;                    | package com.extra;
        two annotations                    | @A @B(1) package com.extra;                          | package com.extra;
        a ) in a string argument           | @A(focus = ")") package com.extra;                   | package com.extra;
        an escaped quote in the argument   | @A(focus = "x\\") y") package com.extra;          | package com.extra;
        a char argument                    | @A(')') package com.extra;                           | package com.extra;
        nested parentheses                 | @A(x = (1 + 2)) package com.extra;                   | package com.extra;
        only an annotation                 | @AIContext(focus = "x")                              | ''
        an unterminated argument           | @A(focus = "x                                        | ''
        an unclosed argument list          | @A(x = 1 package com.extra;                          | ''
        a comment is left alone            | // the package com.extra;                            | // the package com.extra;
        a word before is left alone        | public class X {} // package p;                      | public class X {} // package p;
        """)
    void leadingAnnotationsAreSkipped(String shape, String line, String expected) {
        assertEquals(expected, PartialRoundDetector.afterLeadingAnnotations(line), shape);
    }
}
