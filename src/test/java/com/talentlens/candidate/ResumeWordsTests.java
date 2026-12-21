package com.talentlens.candidate;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ResumeWordsTests {

    @Test
    void splitsOnWhitespaceAndPunctuationAndLowerCases() {
        assertThat(ResumeWords.of("  Node.js, Spring-Boot\tKAFKA "))
                .containsExactly("node", "js", "spring", "boot", "kafka");
    }

    @Test
    void keepsPlusAndHashAndDropsRepeats() {
        assertThat(ResumeWords.of("C++ c# C++")).containsExactly("c++", "c#");
    }

    @Test
    void treatsLikeWildcardsAsSeparators() {
        assertThat(ResumeWords.of("100%_java\\")).containsExactly("100", "java");
    }

    @Test
    void findsNoWordsInBlankOrPunctuationOnlyQueries() {
        assertThat(ResumeWords.of(null)).isEmpty();
        assertThat(ResumeWords.of("   ")).isEmpty();
        assertThat(ResumeWords.of("?!.")).isEmpty();
    }

    @Test
    void hasOneBlankForEachSeparator() {
        assertThat(ResumeWords.BLANKS).isBlank().hasSameSizeAs(ResumeWords.SEPARATORS);
    }
}
