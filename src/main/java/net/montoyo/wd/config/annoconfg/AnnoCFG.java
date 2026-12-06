/*
 * Copyright (C) 2019 BARBOTIN Nicolas
 *
 * Rewritten for Fabric: the annotation driven config is now backed by a plain JSON file
 * instead of ForgeConfigSpec, so the config classes themselves stay unchanged.
 */

package net.montoyo.wd.config.annoconfg;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.fabricmc.loader.api.FabricLoader;
import net.montoyo.wd.config.annoconfg.annotation.format.CFGSegment;
import net.montoyo.wd.config.annoconfg.annotation.format.Comment;
import net.montoyo.wd.config.annoconfg.annotation.format.Config;
import net.montoyo.wd.config.annoconfg.annotation.format.Name;
import net.montoyo.wd.config.annoconfg.annotation.format.Skip;
import net.montoyo.wd.config.annoconfg.annotation.value.Default;
import net.montoyo.wd.config.annoconfg.annotation.value.DoubleRange;
import net.montoyo.wd.config.annoconfg.annotation.value.IntRange;
import net.montoyo.wd.config.annoconfg.annotation.value.LongRange;
import net.montoyo.wd.utilities.Log;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AnnoCFG {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final List<AnnoCFG> CONFIGS = new ArrayList<>();

	private final Class<?> owner;
	private final Map<String, Field> fields = new LinkedHashMap<>();
	private final Map<String, JsonElement> defaults = new LinkedHashMap<>();
	private final Map<String, List<String>> comments = new LinkedHashMap<>();
	private JsonObject loaded = new JsonObject();
	private Path file;
	private final Method postLoad;

	public AnnoCFG(Class<?> clazz) {
		owner = clazz;

		Method m = null;
		try {
			m = clazz.getDeclaredMethod("postLoad");
			m.setAccessible(true);
		} catch (Throwable ignored) {
		}
		postLoad = m;

		Config descriptor = clazz.getAnnotation(Config.class);
		String pth = descriptor != null ? descriptor.path() : "";
		if (!pth.isEmpty() && !pth.endsWith("/")) pth += "/";
		String typeName = descriptor != null ? descriptor.type().name().toLowerCase() : "common";
		file = FabricLoader.getInstance().getConfigDir().resolve(pth + "webdisplays_" + typeName + ".json");

		collect("", clazz);
		load();
		CONFIGS.add(this);
	}

	public static void reloadAll() {
		for (AnnoCFG cfg : CONFIGS) cfg.load();
	}

	private void collect(String prefix, Class<?> clazz) {
		for (Field field : clazz.getFields()) {
			if (!Modifier.isStatic(field.getModifiers())) continue;
			if (field.getAnnotation(Skip.class) != null) continue;
			if (field.getType() == AnnoCFG.class) continue;

			Name name = field.getAnnotation(Name.class);
			String key = prefix + (name != null ? name.value() : field.getName());
			Default def = field.getAnnotation(Default.class);
			Object value = defaultValue(field, def);

			fields.put(key, field);
			defaults.put(key, toJson(field.getType(), value));

			Comment comment = field.getAnnotation(Comment.class);
			if (comment != null) comments.put(key + "__comment", List.of(comment.value()));
		}

		for (Class<?> nested : clazz.getClasses()) {
			if (!nested.getName().startsWith(clazz.getName() + "$")) continue;
			CFGSegment seg = nested.getAnnotation(CFGSegment.class);
			if (seg == null) continue;
			String key = prefix + seg.value();
			Comment comment = nested.getAnnotation(Comment.class);
			if (comment != null) comments.put(key + "__comment", List.of(comment.value()));
			collect(key + ".", nested);
		}
	}

	private static Object defaultValue(Field field, Default def) {
		Class<?> t = field.getType();
		if (def == null) {
			if (t == boolean.class) return false;
			if (t == int.class) return 0;
			if (t == long.class) return 0L;
			if (t == double.class) return 0.0;
			if (t == float.class) return 0.0f;
			if (t == String.class) return "";
			if (t == String[].class) return new String[0];
			return null;
		}
		if (t == boolean.class) return def.valueBoolean();
		if (t == int.class) return def.valueI();
		if (t == long.class) return def.valueL();
		if (t == double.class) return def.valueD();
		if (t == float.class) return def.valueF();
		if (t == String.class) return def.valueStr();
		if (t == String[].class) return def.valueStr().isEmpty() ? new String[0] : def.valueStr().split(",");
		throw new RuntimeException("Unsupported config type " + t + " for " + field);
	}

	private static JsonElement toJson(Class<?> type, Object value) {
		if (type == String[].class) {
			JsonArray arr = new JsonArray();
			if (value != null) for (String s : (String[]) value) arr.add(s);
			return arr;
		}
		if (value == null) return new JsonPrimitive("");
		if (value instanceof Number num) return new JsonPrimitive(num);
if (value instanceof Boolean bool) return new JsonPrimitive(bool);
return new JsonPrimitive(value.toString());
	}

	private void load() {
		JsonObject onDisk = new JsonObject();
		if (Files.exists(file)) {
			try {
				String txt = Files.readString(file, StandardCharsets.UTF_8);
				JsonElement el = GSON.fromJson(txt, JsonElement.class);
				if (el != null && el.isJsonObject()) onDisk = el.getAsJsonObject();
			} catch (Exception ex) {
				Log.warningEx("Could not read config file %s, using defaults", ex, file);
			}
		}

		JsonObject out = new JsonObject();
		for (Map.Entry<String, Field> e : fields.entrySet()) {
			String key = e.getKey();
			Field field = e.getValue();
			JsonElement def = defaults.get(key);
			JsonElement value = readPath(onDisk, key);
			Object parsed;
			try {
				parsed = value != null ? fromJson(field, value) : fromJson(field, def);
			} catch (Exception ex) {
				Log.warning("Invalid config value for %s, using default", key);
				parsed = fromJson(field, def);
			}
			parsed = clamp(field, parsed);
			try {
				field.set(null, parsed);
			} catch (IllegalAccessException ex) {
				Log.errorEx("Could not set config field %s", ex, key);
			}
			writePath(out, key, toJson(field.getType(), parsed));
		}

		// keep comments around in the file
		for (Map.Entry<String, List<String>> e : comments.entrySet()) {
			JsonArray arr = new JsonArray();
			for (String s : e.getValue()) arr.add(s);
			writePath(out, e.getKey(), arr);
		}

		loaded = out;
		postLoad();

		// postLoad() may repair values; persist those repairs instead of the raw file contents.
		for (Map.Entry<String, Field> e : fields.entrySet()) {
			try {
				writePath(out, e.getKey(), toJson(e.getValue().getType(), e.getValue().get(null)));
			} catch (IllegalAccessException ignored) {
			}
		}

		save();
	}

	private static JsonElement readPath(JsonObject obj, String dotted) {
		String[] parts = dotted.split("\\.");
		JsonElement cur = obj;
		for (String p : parts) {
			if (cur == null || !cur.isJsonObject()) return null;
			cur = cur.getAsJsonObject().get(p);
		}
		return cur;
	}

	private static void writePath(JsonObject obj, String dotted, JsonElement value) {
		String[] parts = dotted.split("\\.");
		JsonObject cur = obj;
		for (int i = 0; i < parts.length - 1; i++) {
			JsonElement next = cur.get(parts[i]);
			if (next == null || !next.isJsonObject()) {
				JsonObject child = new JsonObject();
				cur.add(parts[i], child);
				cur = child;
			} else {
				cur = next.getAsJsonObject();
			}
		}
		cur.add(parts[parts.length - 1], value);
	}

	private static Object fromJson(Field field, JsonElement el) {
		Class<?> t = field.getType();

		// Comments used to be written under the value key; never accept a container where a scalar is expected.
		if (t != String[].class && (el.isJsonArray() || el.isJsonObject()))
			throw new RuntimeException("Expected a scalar value for " + field.getName());

		if (t == boolean.class) return el.getAsBoolean();
		if (t == int.class) return el.getAsInt();
		if (t == long.class) return el.getAsLong();
		if (t == double.class) return el.getAsDouble();
		if (t == float.class) return el.getAsFloat();
		if (t == String.class) return el.getAsString();
		if (t == String[].class) {
			if (!el.isJsonArray())
				throw new RuntimeException("Expected an array value for " + field.getName());

			JsonArray arr = el.getAsJsonArray();
			String[] ret = new String[arr.size()];
			for (int i = 0; i < ret.length; i++) ret[i] = arr.get(i).getAsString();
			return ret;
		}
		throw new RuntimeException("Unsupported config type " + t);
	}

	private static Object clamp(Field field, Object value) {
		if (value instanceof Integer v) {
			IntRange r = field.getAnnotation(IntRange.class);
			if (r != null) return Math.max(r.minV(), Math.min(r.maxV(), v));
		} else if (value instanceof Long v) {
			LongRange r = field.getAnnotation(LongRange.class);
			if (r != null) return Math.max(r.minV(), Math.min(r.maxV(), v));
		} else if (value instanceof Double v) {
			DoubleRange r = field.getAnnotation(DoubleRange.class);
			if (r != null) return Math.max(r.minV(), Math.min(r.maxV(), v));
		}
		return value;
	}

	private void save() {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(loaded), StandardCharsets.UTF_8);
		} catch (IOException ex) {
			Log.errorEx("Could not save config file %s", ex, file);
		}
	}

	private void postLoad() {
		if (postLoad == null) return;
		try {
			postLoad.invoke(null);
		} catch (Throwable t) {
			Log.errorEx("Could not run postLoad for %s", t, owner.getName());
		}
	}
}
