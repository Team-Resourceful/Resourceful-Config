package com.teamresourceful.resourcefulconfig.api.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
public @interface ListUnion {

    Variant[] value();

    @Retention(RetentionPolicy.RUNTIME)
    @interface Variant {

        String id();

        Class<?> type();

        String translation() default "";
    }
}
