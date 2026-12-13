package dev.tsumiki.ticket;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ChecklistsTest {

    @Test
    void countsTickedAndAllItemsOutsideCodeFences() {
        String markdown = """
                Plan:
                - [x] done with dash
                * [X] done with star
                + [ ] open with plus
                  - [ ] indented
                - [] not an item
                - plain bullet
                ```
                - [x] inside a fence
                ```
                """;

        assertThat(Checklists.count(markdown)).isEqualTo(new Progress(2, 4));
    }

    @Test
    void returnsNullWithoutItems() {
        assertThat(Checklists.count("Just text\n- a bullet")).isNull();
        assertThat(Checklists.count("")).isNull();
    }
}
