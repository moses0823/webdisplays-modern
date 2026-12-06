/*
 * Copyright (C) 2019 BARBOTIN Nicolas
 */

package net.montoyo.wd.config.annoconfg.annotation.format;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Config {
	Type type();

	String path() default "";

	enum Type {
		COMMON,
		CLIENT,
		SERVER
	}
}
