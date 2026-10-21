package net.netzgut.eclipse.derivative.internal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RelativePathsTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', emptyValue = "", textBlock = """
        # path  | parent | last segment
        a/b/c   | a/b    | c
        a       | ''     | a
        ''      | ''     | ''
        """)
    void splitsOffTheLastSegment(String path, String expectedParent, String expectedLastSegment) {
        // ACT
        String parent = RelativePaths.parentOf(path);
        String lastSegment = RelativePaths.lastSegment(path);

        // ASSERT
        assertEquals(expectedParent, parent);
        assertEquals(expectedLastSegment, lastSegment);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', emptyValue = "", textBlock = """
        # parent | child | joined
        a        | b/c   | a/b/c
        ''       | b     | b
        a        | ''    | a
        ''       | ''    | ''
        """)
    void joinsWithOneSlash(String parent, String child, String expected) {
        // ACT
        String joined = RelativePaths.join(parent, child);

        // ASSERT
        assertEquals(expected, joined);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', emptyValue = "", textBlock = """
        # base | path    | relative
        a      | a/b/c   | b/c
        ''     | a/b     | a/b
        a/b    | a/b/c   | c
        """)
    void relativeToABaseAbove(String base, String path, String expected) {
        // ACT
        String relative = RelativePaths.relativeTo(base, path);

        // ASSERT
        assertEquals(expected, relative);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', emptyValue = "", textBlock = """
        # base | path
        a      | a
        a      | ab/c
        a/b    | a
        """)
    void notRelativeToABaseThatIsNotStrictlyAbove(String base, String path) {
        // ACT
        String relative = RelativePaths.relativeTo(base, path);

        // ASSERT
        assertNull(relative);
    }

    @Test
    void fromTheRootDownListsEveryFolderOnTheWay() {
        // ACT
        List<String> folders = RelativePaths.fromTheRootDown("a/b/c");
        List<String> rootOnly = RelativePaths.fromTheRootDown("");

        // ASSERT
        assertEquals(List.of("", "a", "a/b", "a/b/c"), folders);
        assertEquals(List.of(""), rootOnly);
    }
}
