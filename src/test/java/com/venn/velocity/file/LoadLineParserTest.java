package com.venn.velocity.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.venn.velocity.load.domain.LoadAttempt;
import com.venn.velocity.load.domain.Money;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class LoadLineParserTest {

    private final LoadLineParser parser = new LoadLineParser(JsonMapper.builder().build());

    @Test
    void parsesLoad() throws Exception {
        assertThat(parser.parse(line("15887", "528", "$3318.47", "2000-01-01T00:00:00Z")))
                .isEqualTo(new LoadAttempt(
                        "15887", "528", Money.of("3318.47"), Instant.parse("2000-01-01T00:00:00Z")));
    }

    @Test
    void ignoresUnknownFields() throws Exception {
        String line = """
                {"id":"1","customer_id":"2","load_amount":"$1","time":"2000-01-01T00:00:00Z","note":"x"}""";

        assertThat(parser.parse(line).amount()).isEqualTo(Money.of("1.00"));
    }

    @Test
    void acceptsLargestAmountTheDatabaseCanHold() throws Exception {
        assertThat(parser.parse(line("1", "2", "$99999999999999999.99", "2000-01-01T00:00:00Z")).amount())
                .isEqualTo(Money.of("99999999999999999.99"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "{\"id\":\"1\"", "null", "[]", "42", "{} {}"})
    void rejectsAnythingButAJsonObject(String line) {
        assertThatThrownBy(() -> parser.parse(line))
                .isInstanceOf(InvalidLoadException.class)
                .hasMessage("not a valid JSON load object");
    }

    @Test
    void rejectsRepeatedField() {
        String line = line("1", "2", "$1.00", "2000-01-01T00:00:00Z")
                .replace("}", ",\"load_amount\":\"$9000.00\"}");

        assertThatThrownBy(() -> parser.parse(line))
                .isInstanceOf(InvalidLoadException.class)
                .hasMessage("not a valid JSON load object");
    }

    @Test
    void rejectsIdWithControlCharacters() {
        assertThatThrownBy(() -> parser.parse(line("1\\nINFO forged entry", "2", "$1", "2000-01-01T00:00:00Z")))
                .isInstanceOf(InvalidLoadException.class)
                .hasMessage("id contains control characters");
    }

    @ParameterizedTest
    @CsvSource({"id", "customer_id", "load_amount", "time"})
    void rejectsMissingField(String field) {
        String line = line("1", "2", "$1.00", "2000-01-01T00:00:00Z").replace('"' + field + '"', "\"other\"");

        assertThatThrownBy(() -> parser.parse(line))
                .isInstanceOf(InvalidLoadException.class)
                .hasMessage(field + " is missing");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "$", "123.45", "-$1.00", "$-1.00", "$1.001", "$1,000.00", "$1e3", "$.50", "€1.00", " $1.00",
            "$0", "$0.00", "$100000000000000000.00"})
    void rejectsInvalidAmount(String amount) {
        assertThatThrownBy(() -> parser.parse(line("1", "2", amount, "2000-01-01T00:00:00Z")))
                .isInstanceOf(InvalidLoadException.class)
                .hasMessageStartingWith("load_amount");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "yesterday", "2000-01-01", "2000-01-01T00:00:00", "2000-02-30T00:00:00Z",
            "+999999999-12-31T23:59:59Z", "-0001-01-01T00:00:00Z"})
    void rejectsInvalidTime(String time) {
        assertThatThrownBy(() -> parser.parse(line("1", "2", "$1.00", time)))
                .isInstanceOf(InvalidLoadException.class)
                .hasMessageStartingWith("time");
    }

    @Test
    void rejectsIdTooLongForTheDatabase() throws Exception {
        assertThat(parser.parse(line("x".repeat(64), "2", "$1", "2000-01-01T00:00:00Z")).loadId()).hasSize(64);
        assertThatThrownBy(() -> parser.parse(line("x".repeat(65), "2", "$1", "2000-01-01T00:00:00Z")))
                .isInstanceOf(InvalidLoadException.class)
                .hasMessageStartingWith("id is longer");
    }

    private static String line(String id, String customerId, String amount, String time) {
        return "{\"id\":\"%s\",\"customer_id\":\"%s\",\"load_amount\":\"%s\",\"time\":\"%s\"}"
                .formatted(id, customerId, amount, time);
    }
}
