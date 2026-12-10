package dev.tsumiki.mcp;

import dev.tsumiki.common.ValidationException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** The arguments of a tool call, read with the type of their parameter; wrong input becomes a {@link ValidationException}. */
public final class Arguments {

    private final Map<String, Object> values;

    public Arguments(Map<String, Object> values) {
        this.values = values == null ? Map.of() : values;
    }

    String string(String name) {
        Object value = values.get(name);
        if (value == null || value instanceof String) {
            return (String) value;
        }
        throw new ValidationException(name, "must be a string");
    }

    String requiredString(String name) {
        String value = string(name);
        if (value == null) {
            throw new ValidationException(name, "is required");
        }
        return value;
    }

    Long integer(String name) {
        Object value = values.get(name);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number && number.doubleValue() == number.longValue()) {
            return number.longValue();
        }
        throw new ValidationException(name, "must be an integer");
    }

    long requiredInteger(String name) {
        Long value = integer(name);
        if (value == null) {
            throw new ValidationException(name, "is required");
        }
        return value;
    }

    LocalDate date(String name) {
        String value = string(name);
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new ValidationException(name, "must be a date like 2026-12-14");
        }
    }

    <E extends Enum<E>> E enumValue(String name, Class<E> type) {
        String value = string(name);
        return value == null ? null : parse(name, type, value);
    }

    <E extends Enum<E>> E requiredEnum(String name, Class<E> type) {
        return parse(name, type, requiredString(name));
    }

    <E extends Enum<E>> List<E> enumList(String name, Class<E> type) {
        Object value = values.get(name);
        if (value == null) {
            return null;
        }
        if (!(value instanceof List<?> list)) {
            throw new ValidationException(name, "must be a list");
        }
        return list.stream().map(item -> parse(name, type, String.valueOf(item))).toList();
    }

    private static <E extends Enum<E>> E parse(String name, Class<E> type, String value) {
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException e) {
            throw new ValidationException(name, "must be one of " + Arrays.toString(type.getEnumConstants()));
        }
    }
}
