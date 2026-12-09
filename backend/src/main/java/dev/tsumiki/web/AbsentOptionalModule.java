package dev.tsumiki.web;

import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.DeserializationConfig;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.deser.Deserializers;
import tools.jackson.databind.ext.jdk8.Jdk8OptionalDeserializer;
import tools.jackson.databind.jsontype.TypeDeserializer;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.type.ReferenceType;

/**
 * PATCH bodies use {@link Optional} for clearable fields: an absent field becomes {@code null}
 * (unchanged), a JSON {@code null} becomes {@link Optional#empty()} (clear). Jackson's own
 * Optional support maps both to empty, and there is no setting to tell them apart.
 */
@Component
class AbsentOptionalModule extends SimpleModule {

    AbsentOptionalModule() {
        super("absent-optional");
    }

    @Override
    public void setupModule(SetupContext context) {
        context.addDeserializers(new Deserializers.Base() {
            @Override
            public ValueDeserializer<?> findReferenceDeserializer(ReferenceType type, DeserializationConfig config,
                    BeanDescription.Supplier description, TypeDeserializer contentTypeDeserializer,
                    ValueDeserializer<?> contentDeserializer) {
                return type.hasRawClass(Optional.class)
                        ? new AbsentAsNull(type, contentTypeDeserializer, contentDeserializer)
                        : null;
            }

            @Override
            public boolean hasDeserializerFor(DeserializationConfig config, Class<?> valueType) {
                return valueType == Optional.class;
            }
        });
    }

    private static final class AbsentAsNull extends Jdk8OptionalDeserializer {

        AbsentAsNull(JavaType type, TypeDeserializer typeDeserializer, ValueDeserializer<?> deserializer) {
            super(type, null, typeDeserializer, deserializer);
        }

        @Override
        public AbsentAsNull withResolved(TypeDeserializer typeDeserializer, ValueDeserializer<?> deserializer) {
            return new AbsentAsNull(_fullType, typeDeserializer, deserializer);
        }

        @Override
        public Object getAbsentValue(DeserializationContext context) {
            return null;
        }
    }
}
