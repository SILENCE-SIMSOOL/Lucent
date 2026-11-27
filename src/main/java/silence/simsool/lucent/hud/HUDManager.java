package silence.simsool.lucent.hud;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.List;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import silence.simsool.lucent.Lucent;
import silence.simsool.lucent.config.ModManager;
import silence.simsool.lucent.general.enums.Align;
import silence.simsool.lucent.general.enums.RenderType;
import silence.simsool.lucent.general.models.abstracts.LucentHUD;
import silence.simsool.lucent.general.models.abstracts.Mod;
import silence.simsool.lucent.general.utils.useful.UDisplay;
import silence.simsool.lucent.general.utils.useful.UScreen;
import silence.simsool.lucent.skija.compositor.SkijaCompositor;
import silence.simsool.lucent.ui.screens.EditHUDScreen;
import silence.simsool.lucent.ui.utils.URender;
import silence.simsool.lucent.ui.utils.skija.SkijaRenderer;
import silence.simsool.lucent.ui.utils.skija.Fonts;

public class HUDManager {

	private final List<LucentHUD> huds = new ArrayList<>();
	private final Map<File, JsonObject> loadedConfigs = new HashMap<>();
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private boolean cachedHasSkija = false;
	private final List<Object> currentSkijaCacheKey = new ArrayList<>();
	private final List<Object> lastSkijaCacheKey = new ArrayList<>();
	private final Map<LucentHUD, Object> frameSkijaCacheKeys = new IdentityHashMap<>();
	private boolean hasValidLastSkijaCache = false;
	private int lastCheckedScreenW = -1;
	private int lastCheckedScreenH = -1;
	private GuiGraphicsExtractor currentGraphics;
	private final Runnable drawSkijaHuds = () -> {
		if (currentGraphics == null) return;
		float gs = SkijaRenderer.getStandardGuiScale();
		int vw = (int) Math.ceil(UDisplay.getScreenWidth() / gs);
		int vh = (int) Math.ceil(UDisplay.getScreenHeight() / gs);
		SkijaRenderer.push();
		SkijaRenderer.scale(gs, gs);
		for (LucentHUD hud : huds) {
			if (hud.isEnabled() && hud.getRenderType() == RenderType.SKIJA) {
				SkijaCompositor.INSTANCE.drawCachedHud(hud, frameSkijaCacheKeys.get(hud), vw, vh, () -> hud.draw(currentGraphics));
			}
		}
		SkijaRenderer.pop();
	};

	private Object hudKey(LucentHUD hud) {
		Object key = hud.getRenderCacheKey();
		return key == null ? null : List.of(key, hud.x, hud.y, hud.scale, hud.alignment,
			UDisplay.getWidth(), UDisplay.getHeight(), UDisplay.getScreenWidth(), UDisplay.getScreenHeight(),
			UDisplay.getGuiScaledWidth(), UDisplay.getGuiScaledHeight(),
			SkijaRenderer.getStandardGuiScale(), Fonts.getRevision(),
			LucentHUD.isEditHudOpen, UDisplay.isDebugScreen()
		);
	}

	public HUDManager() {}

	public void register(LucentHUD hud) {
		register(Lucent.config, hud);
	}

	public void register(ModManager manager, LucentHUD hud) {
		hud.setParentManager(manager);
		huds.add(hud);
		load(hud);
		updateSkijaStatus();
	}

	private void load(LucentHUD hud) {
		ModManager manager = hud.getParentManager();
		File file = manager.getHudConfigFile();
		try {
			JsonObject root = loadedConfigs.computeIfAbsent(file, path -> {
				if (path.exists()) {
					try (BufferedReader reader = Files.newBufferedReader(path.toPath(), StandardCharsets.UTF_8)) {
						JsonObject json = GSON.fromJson(reader, JsonObject.class);
						if (json != null) return json;
					} catch (Exception ignored) {}
				}
				return new JsonObject();
			});
			if (root == null || !root.has("huds")) return;

			JsonObject hudsJson = root.getAsJsonObject("huds");
			if (!hudsJson.has(hud.id)) return;
			JsonObject entry = hudsJson.getAsJsonObject(hud.id);

			if (entry.has("x")) {
				float rawX = entry.get("x").getAsFloat();
				if (!Float.isNaN(rawX) && !Float.isInfinite(rawX)) {
					hud.x = (rawX > 1.1f) ? (rawX / 1920f) : rawX;
				}
			}
			if (entry.has("y")) {
				float rawY = entry.get("y").getAsFloat();
				if (!Float.isNaN(rawY) && !Float.isInfinite(rawY)) {
					hud.y = (rawY > 1.1f) ? (rawY / 1080f) : rawY;
				}
			}
			if (entry.has("scale")) {
				hud.scale = LucentHUD.clampScale(entry.get("scale").getAsFloat());
			}
			if (entry.has("alignment")) {
				try {
					hud.alignment = Align.valueOf(entry.get("alignment").getAsString());
				} catch (IllegalArgumentException ignored) {}
			}
		} catch (Exception e) {}
	}

	public List<LucentHUD> getHUDs() {
		return huds;
	}

	public List<LucentHUD> getHUDsByModule(Class<? extends Mod> moduleClass) {
		if (moduleClass == null) return List.of();
		List<LucentHUD> result = new ArrayList<>();
		for (LucentHUD hud : huds) {
			if (moduleClass.equals(hud.moduleClass)) {
				result.add(hud);
			}
		}
		return result;
	}

	@SuppressWarnings("unchecked")
	public <T extends LucentHUD> T getHUD(Class<T> clazz) {
		for (LucentHUD hud : huds) {
			if (clazz.isAssignableFrom(hud.getClass())) {
				return (T) hud;
			}
		}
		return null;
	}

	public void resetAll() {
		for (LucentHUD hud : huds) {
			hud.reset();
		}
		hasValidLastSkijaCache = false;
		SkijaCompositor.INSTANCE.invalidateHudCache();
		save();
	}

	public void ensureVisibleOnScreen() {
		if (huds.isEmpty() || UDisplay.isMinimized()) return;
		int sw = UDisplay.getScreenWidth();
		int sh = UDisplay.getScreenHeight();
		if (sw <= 0 || sh <= 0) return;

		float gs = SkijaRenderer.getStandardGuiScale();
		float vw = sw / gs;
		float vh = sh / gs;
		if (vw <= 0f || vh <= 0f) return;

		boolean changed = false;
		for (LucentHUD hud : huds) {
			boolean invalid = Float.isNaN(hud.x) || Float.isInfinite(hud.x)
					|| Float.isNaN(hud.y) || Float.isInfinite(hud.y);
			float rx = invalid ? -1f : hud.getRenderX();
			float ry = invalid ? -1f : hud.getRenderY();
			float rw = Math.max(0f, hud.getScaledWidth());
			float rh = Math.max(0f, hud.getScaledHeight());

			boolean outOfBounds = invalid || (rx + rw <= 4f) || (rx >= vw - 4f) || (ry + rh <= 4f) || (ry >= vh - 4f);
			if (outOfBounds) {
				hud.x = switch (hud.alignment) {
					case CENTER -> 0.5f;
					case RIGHT -> Math.min(vw, (vw + rw) / 2f) / vw;
					default -> Math.max(0f, (vw - rw) / 2f) / vw;
				};
				hud.y = Math.max(0f, (vh - rh) / 2f) / vh;
				changed = true;
			}
		}

		if (changed) {
			hasValidLastSkijaCache = false;
			SkijaCompositor.INSTANCE.invalidateHudCache();
			save();
		}
	}

	public void render(GuiGraphicsExtractor graphics) {
		if (UScreen.getScreen() instanceof EditHUDScreen) return;

		if (Lucent.preview) {
			URender.drawImage(graphics, Lucent.PREVIEW_BACKGROUND, 0, 0, UDisplay.getGuiScaledWidth(), UDisplay.getGuiScaledHeight());
		}

		if (huds.isEmpty()) return;

		int sw = UDisplay.getScreenWidth();
		int sh = UDisplay.getScreenHeight();
		if (!UDisplay.isMinimized() && sw > 0 && sh > 0 && (sw != lastCheckedScreenW || sh != lastCheckedScreenH)) {
			lastCheckedScreenW = sw;
			lastCheckedScreenH = sh;
			ensureVisibleOnScreen();
		}

		// mc draw
		for (LucentHUD hud : huds) {
			if (hud.isEnabled() && hud.getRenderType() == RenderType.MINECRAFT) {
				hud.draw(graphics);
			}
		}

		// skija draw
		if (cachedHasSkija) {
			this.currentGraphics = graphics;
			currentSkijaCacheKey.clear();
			frameSkijaCacheKeys.clear();
			boolean canCache = true;
			boolean active = false;
			for (LucentHUD hud : huds) {
				if (!hud.isEnabled() || hud.getRenderType() != RenderType.SKIJA) continue;
				active = true;
				Object key = hudKey(hud);
				frameSkijaCacheKeys.put(hud, key);
				if (key == null) {
					canCache = false;
					continue;
				}
				currentSkijaCacheKey.add(hud);
				currentSkijaCacheKey.add(key);
			}
			if (!active) {
				hasValidLastSkijaCache = false;
				return;
			}
			if (canCache && !currentSkijaCacheKey.isEmpty() && hasValidLastSkijaCache
					&& currentSkijaCacheKey.equals(lastSkijaCacheKey)
					&& SkijaCompositor.INSTANCE.canReuseHud()) {
				SkijaCompositor.INSTANCE.reuseHud(drawSkijaHuds);
				return;
			}
			if (canCache && !currentSkijaCacheKey.isEmpty()) {
				lastSkijaCacheKey.clear();
				lastSkijaCacheKey.addAll(currentSkijaCacheKey);
				hasValidLastSkijaCache = true;
			} else {
				lastSkijaCacheKey.clear();
				hasValidLastSkijaCache = false;
			}
			SkijaCompositor.INSTANCE.invalidateHudCache();
			SkijaRenderer.draw(graphics, 0, 0, UDisplay.getWidth(), UDisplay.getHeight(), drawSkijaHuds);
		}
	}


	public void loadAll() {
		loadedConfigs.clear();
		for (LucentHUD hud : huds) {
			load(hud);
		}
		loadedConfigs.clear();
	}

	public void save() {
		Set<ModManager> managers = new HashSet<>();
		for (LucentHUD hud : huds) managers.add(hud.getParentManager());

		for (ModManager manager : managers) {
			save(manager);
		}
	}

	public void save(ModManager manager) {
		File file = manager.getHudConfigFile();
		loadedConfigs.remove(file);
		if (!file.getParentFile().exists()) file.getParentFile().mkdirs();

		JsonObject root = null;
		if (file.exists()) {
			try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
				root = GSON.fromJson(reader, JsonObject.class);
			} catch (Exception e) {
				Lucent.LOG.warn("Failed to read existing hud config for " + manager + ": " + e.getMessage());
			}
		}

		if (root == null) root = new JsonObject();
		JsonObject hudsJson = root.has("huds") && root.get("huds").isJsonObject() ? root.getAsJsonObject("huds") : new JsonObject();

		for (LucentHUD hud : huds) {
			if (hud.getParentManager() != manager) continue;
			JsonObject entry = new JsonObject();
			entry.addProperty("x", hud.x);
			entry.addProperty("y", hud.y);
			entry.addProperty("scale", hud.scale);
			entry.addProperty("alignment", hud.alignment.name());
			hudsJson.add(hud.id, entry);
		}

		root.add("huds", hudsJson);

		try (BufferedWriter writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
			GSON.toJson(root, writer);
		} catch (Exception e) {
			Lucent.LOG.warn("Failed to save hud configs for " + manager + ": " + e.getMessage());
		}
	}

	private void updateSkijaStatus() {
		this.cachedHasSkija = huds.stream().anyMatch(h -> h.getRenderType() == RenderType.SKIJA);
	}

}