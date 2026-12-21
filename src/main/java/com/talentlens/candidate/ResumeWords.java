package com.talentlens.candidate;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.StringTokenizer;

/**
 * Decides what counts as a word when searching resume text. The same separators split the query and
 * blank out the stored text, so "Node.js" and "node js" match each other. '+' and '#' are kept because
 * they are part of names such as C++ and C#. The LIKE wildcards and the backslash are separators, so a
 * word never needs escaping in a LIKE pattern.
 */
final class ResumeWords {

    /** Whitespace, punctuation, and the bullets, dashes and quotes that extracted PDF text is full of. */
    static final String SEPARATORS = " \t\r\n\f.,;:!?()[]{}<>/\\|\"'`-_*&%=~@"
            + "\u00a0\u00b7\u2013\u2014\u2018\u2019\u201c\u201d\u2022\u2026";

    /** One space for each separator, as the replacement argument of the SQL translate function. */
    static final String BLANKS = " ".repeat(SEPARATORS.length());

    private ResumeWords() {
    }

    /**
     * Returns the distinct lower-cased words of a query, in order; empty when the query is null or holds
     * only separators.
     */
    static Set<String> of(String query) {
        Set<String> words = new LinkedHashSet<>();
        if (query != null) {
            StringTokenizer tokens = new StringTokenizer(query.toLowerCase(), SEPARATORS);
            while (tokens.hasMoreTokens()) {
                words.add(tokens.nextToken());
            }
        }
        return words;
    }
}
