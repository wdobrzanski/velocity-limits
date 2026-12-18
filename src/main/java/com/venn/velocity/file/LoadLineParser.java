package com.venn.velocity.file;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.venn.velocity.load.domain.LoadAttempt;
import com.venn.velocity.load.domain.Money;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.json.JsonMapper;

@Component
class LoadLineParser {

    // Match the columns in schema.sql, so that oversized values are invalid lines, not database errors.
    private static final int MAX_ID_LENGTH = 64;
    private static final Pattern AMOUNT = Pattern.compile("\\$(\\d{1,17}(?:\\.\\d{1,2})?)");

    private final ObjectReader reader;

    LoadLineParser(JsonMapper json) {
        // A repeated key would make the load ambiguous, for example two different amounts.
        this.reader = json.readerFor(LoadRequest.class).with(StreamReadFeature.STRICT_DUPLICATE_DETECTION);
    }

    LoadAttempt parse(String line) throws InvalidLoadException {
        LoadRequest request = read(line);
        return new LoadAttempt(
                requireId("id", request.id()),
                requireId("customer_id", request.customerId()),
                parseAmount(request.loadAmount()),
                parseTime(request.time()));
    }

    private LoadRequest read(String line) throws InvalidLoadException {
        LoadRequest request;
        try {
            request = reader.readValue(line);
        } catch (JacksonException e) {
            request = null;
        }
        if (request == null) {
            throw new InvalidLoadException("not a valid JSON load object");
        }
        return request;
    }

    private static String requireId(String field, String value) throws InvalidLoadException {
        if (value == null || value.isBlank()) {
            throw new InvalidLoadException(field + " is missing");
        }
        if (value.length() > MAX_ID_LENGTH) {
            throw new InvalidLoadException(field + " is longer than " + MAX_ID_LENGTH + " characters");
        }
        // IDs are logged, so a line break in one could forge log entries.
        if (value.chars().anyMatch(Character::isISOControl)) {
            throw new InvalidLoadException(field + " contains control characters");
        }
        return value;
    }

    private static Money parseAmount(String value) throws InvalidLoadException {
        if (value == null) {
            throw new InvalidLoadException("load_amount is missing");
        }
        Matcher matcher = AMOUNT.matcher(value);
        if (!matcher.matches()) {
            throw new InvalidLoadException("load_amount is not a dollar amount like $123.45");
        }
        Money amount = Money.of(matcher.group(1));
        if (!amount.isGreaterThan(Money.ZERO)) {
            throw new InvalidLoadException("load_amount must be greater than zero");
        }
        return amount;
    }

    private static Instant parseTime(String value) throws InvalidLoadException {
        if (value == null) {
            throw new InvalidLoadException("time is missing");
        }
        // Signed years are outside 0000-9999. Extreme ones parse but overflow date arithmetic.
        if (value.startsWith("+") || value.startsWith("-")) {
            throw new InvalidLoadException("time is out of range");
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw new InvalidLoadException("time is not an ISO-8601 timestamp like 2018-01-01T00:00:00Z");
        }
    }

    private record LoadRequest(
            String id,
            @JsonProperty("customer_id") String customerId,
            @JsonProperty("load_amount") String loadAmount,
            String time) {
    }
}
