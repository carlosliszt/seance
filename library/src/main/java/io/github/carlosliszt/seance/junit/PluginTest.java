/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.junit;

import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Starts a server with plugins for the tests of a class, which can have a
 * {@link io.github.carlosliszt.seance.server.TestServer} as a parameter. Players leave after each test.
 *
 * <p>Without {@code seance.server}, the tests are skipped.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@ExtendWith(SeanceExtension.class)
public @interface PluginTest {

    /**
     * Jars of the plugins, from the folder of the project.
     */
    String[] value();

    /**
     * Name of a server used by all the classes that say the same name and plugins. Empty for a server of its own.
     *
     * @see SeanceExtension#shared
     * @since 1.2.0
     */
    String server() default "";
}
