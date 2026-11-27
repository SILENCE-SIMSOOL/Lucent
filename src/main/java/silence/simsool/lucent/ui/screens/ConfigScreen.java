package silence.simsool.lucent.ui.screens;

import java.awt.Color;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Stack;

import com.mojang.blaze3d.platform.InputConstants;
import org.joml.Matrix3x2fStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import silence.simsool.lucent.Lucent;
import silence.simsool.lucent.config.LucentConfig;
import silence.simsool.lucent.config.ModManager;
import silence.simsool.lucent.config.api.LucentAPI;
import silence.simsool.lucent.guide.GuideTarget;
import silence.simsool.lucent.events.impl.ConfigEvent;
import silence.simsool.lucent.general.enums.Align;
import silence.simsool.lucent.general.enums.RenderType;
import silence.simsool.lucent.general.models.abstracts.LucentHUD;
import silence.simsool.lucent.general.models.abstracts.Mod;
import silence.simsool.lucent.general.models.data.KeyBind;
import silence.simsool.lucent.general.models.data.LucentTheme;
import silence.simsool.lucent.general.models.data.NavState;
import silence.simsool.lucent.general.models.interfaces.annotations.ModConfig;
import silence.simsool.lucent.general.models.interfaces.annotations.ModConfigExtra;
import silence.simsool.lucent.general.utils.ClientHandler;
import silence.simsool.lucent.general.utils.L10n;
import silence.simsool.lucent.general.utils.LucentCategory;
import silence.simsool.lucent.general.utils.LucentUtils;
import silence.simsool.lucent.general.utils.OSUtils;
import silence.simsool.lucent.general.utils.useful.UChat;
import silence.simsool.lucent.general.utils.useful.UDesktop;
import silence.simsool.lucent.general.utils.useful.UDisplay;
import silence.simsool.lucent.general.utils.useful.UMouse;
import silence.simsool.lucent.ui.manager.LucentResourceManager;
import silence.simsool.lucent.ui.theme.ThemeManager;
import silence.simsool.lucent.ui.utils.UAnimation;
import silence.simsool.lucent.ui.utils.UColor;
import silence.simsool.lucent.ui.utils.UIColors;
import silence.simsool.lucent.ui.utils.URender;
import silence.simsool.lucent.ui.utils.skija.Fonts;
import silence.simsool.lucent.ui.utils.skija.Image;
import silence.simsool.lucent.ui.utils.skija.SkijaRenderer;
import silence.simsool.lucent.ui.widget.UIWidget;
import silence.simsool.lucent.ui.widget.components.ActionButton;
import silence.simsool.lucent.ui.widget.components.KeyBindButton;
import silence.simsool.lucent.ui.widget.components.Selector;
import silence.simsool.lucent.ui.widget.components.Slider;
import silence.simsool.lucent.ui.widget.components.TextBox;
import silence.simsool.lucent.ui.widget.components.ToggleButton;
import silence.simsool.lucent.ui.widget.components.color.ColorPickerButton;

public class ConfigScreen extends Screen {

	private static final String ICON_HOME            = "\uE88A";
	private static final String ICON_ACCOUNT         = "\uE853";
	private static final String ICON_PALETTE         = "\uE40A";
	private static final String ICON_SETTINGS        = "\uE8B8";
	private static final String ICON_MOSAIC          = "\uE660";
	private static final String ICON_LOGOUT          = "\uE9BA";
	private static final String ICON_SEARCH          = "\uE8B6";
	private static final String ICON_EDIT            = "\uE3C9";
	private static final String ICON_DELETE          = "\uE872";
	private static final String ICON_FAVORITE        = "\uE87D";
	private static final String ICON_FAVORITE_BORDER = "\uE87E";
	private static final String ICON_REFRESH         = "\uE5D5";
	private static final String ICON_FOLDER          = "\uE2C8";
	private static final String ICON_INFO            = "\uE88F";
	private static final String ICON_COPYRIGHT       = "\uE90C";
	private static final String ICON_CODE            = "\uE86F";

	private static final int WINDOW_W  = 1100;
	private static final int WINDOW_H  = 680;
	private static final int PREVIEW_W = 320;
	private static final int PREVIEW_GAP = 16;
	private static final int SIDEBAR_W = 210;
	private static final int TOPBAR_H  = 72;
	private static final int PAD       = 24;
	private static final int SCROLLBAR_W = 6;

	private int winX, winY;
	private int previewX, previewY, previewW, previewH;
	private int contentX, contentY, contentW, contentH;
	private int scissorY, scissorH;

	private boolean scrollbarDragging = false;

	private final Map<String, Float> toggleAnimCache = new HashMap<>();
	private final ModManager moduleManager;
	private Mod currentModSettings = null;
	private String currentCategory = "All";
	private String currentSidebarPage = "Mods";
	private String lastSearchQuery = "";

	private final Stack<NavState> history = new Stack<>();
	private final Stack<NavState> forwardHistory = new Stack<>();

	private static final Map<Class<?>, List<Object>> modMemberCache = new HashMap<>();

	private final List<UIWidget> widgets = new ArrayList<>();
	private final List<UIWidget> overlayWidgets = new ArrayList<>();

	private EditBox searchField;
	private boolean searchFocused = false;

	private double scrollOffset = 0;
	private double maxScroll    = 0;
	private final Map<String, Double> categoryScrollMap = new HashMap<>();

	private String getNavKey() {
		if (currentModSettings != null) {
			return "ModSettings:" + currentModSettings.name;
		}
		return currentSidebarPage + ":" + currentCategory;
	}

	private float uiScale = 1.0f;
	private float openAnimationProgress = 0f;
	private long startTime = -1L;
	private long closeStartTime = -1L;
	private boolean closing = false;

	private Mod initialMod = null;
	private int lastScreenWidth = 0;
	private int lastScreenHeight = 0;

	public ConfigScreen(ModManager moduleManager) {
		super(Component.literal(L10n.translate("lucent.config.title")));
		this.moduleManager = moduleManager;
	}

	public float getUiScale() {
		return this.uiScale;
	}

	public double getScrollOffset() {
		return this.scrollOffset;
	}

	/** 특정 모듈의 세부설정으로 바로 진입 */
	public ConfigScreen(ModManager moduleManager, Mod mod) {
		super(Component.literal(L10n.translate("lucent.config.title")));
		this.moduleManager = moduleManager;
		this.initialMod = mod;
	}


	/** Read-only guide state and target bounds; the tour uses the same widgets as normal interaction. */
	public ModManager getGuideManager() { return moduleManager; }
	public String getGuidePage() { return currentSidebarPage; }
	public String getGuideQuery() { return searchField == null ? "" : searchField.getValue(); }
	public boolean isGuideSettingsOpen() { return currentModSettings != null; }

	public GuideTarget getGuideTarget(String name) {
		float x, y, w, h;
		if (name.equals("search")) {
			x = winX + WINDOW_W - 200 - PAD; y = winY + (TOPBAR_H - 32) / 2f; w = 200; h = 32;
		} else if (name.equals("settings")) {
			for (UIWidget widget : widgets) {
				if (widget instanceof ModCardWidget && widget.getY() - scrollOffset >= scissorY
						&& widget.getY() - scrollOffset + widget.getHeight() <= scissorY + scissorH) {
					return guideBounds(widget.getX() + widget.getWidth() - 36,
						(float) (widget.getY() - scrollOffset + widget.getHeight() - 30), 36, 30);
				}
			}
			return null;
		} else {
			int offset = switch (name) {
				case "Mods" -> 96;
				case "Profiles" -> 132;
				case "Themes" -> 200;
				case "Preferences" -> 236;
				default -> -1;
			};
			if (offset < 0) return null;
			x = winX + 16; y = winY + offset; w = SIDEBAR_W - 32; h = 36;
		}
		return guideBounds(x, y, w, h);
	}

	private GuideTarget guideBounds(float x, float y, float w, float h) {
		float scale = SkijaRenderer.getStandardGuiScale() * uiScale
			* UDisplay.getGuiScaledWidth() / UDisplay.getScreenWidth();
		return new GuideTarget(x * scale, y * scale, w * scale, h * scale);
	}

	/** Keyboard alternative to the highlighted mouse target; never toggles a module. */
	public void activateGuideTarget(String target) {
		if (target.equals("search")) {
			if (!currentSidebarPage.equals("Mods") || currentModSettings != null) pushNav("Mods", null, "All");
			searchField.setFocused(true);
			setFocused(searchField);
		} else if (target.equals("settings")) {
			if (currentModSettings != null) return;
			for (UIWidget widget : widgets) {
				if (widget instanceof ModCardWidget card) {
					pushNav("Mods", card.mod, currentCategory);
					return;
				}
			}
			searchField.setValue("");
			refreshUI();
		} else if (List.of("Mods", "Profiles", "Themes", "Preferences").contains(target)) {
			pushNav(target, null, "All");
		}
	}

	private record ColorSegment(String text, int color) {}

	private class CategoryLabelWidget extends UIWidget {

		private final String name;
		public CategoryLabelWidget(int x, int y, int w, String name) {
			super(x, y, w, 32);
			this.name = name;
		}
		@Override
		protected void renderWidget(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
			String catName = L10n.translate(name).toUpperCase();
			float fontSize = 12f;
			int color = UIColors.MUTED; 
			float indent = 8f;

			SkijaRenderer.text(catName, x + indent, y + 14, Fonts.PRETENDARD_SEMIBOLD, color, fontSize);

			float textW = SkijaRenderer.textWidth(catName, Fonts.PRETENDARD_SEMIBOLD, fontSize);
			float lineX = x + indent + textW + 16;
			float lineW = (x + width - 6) - lineX;
			if (lineW > 0) SkijaRenderer.rect(lineX, y + 20, lineW, 1.5f, UIColors.withAlpha(color, 40));
		}

	}

	private class ModCardWidget extends UIWidget {

		private final Mod mod;
		private static final int BAR_H = 30;

		public ModCardWidget(int x, int y, int w, int h, Mod mod) {
			super(x, y, w, h);
			this.mod = mod;
		}

		@Override
		protected void renderWidget(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
			boolean hov = mx >= x && mx <= x + width && my >= y && my <= y + height;
			int topBg   = hov ? UIColors.CARD_HOVER : UIColors.CARD_BG;
			int barBg;
			int activeColor = UIColors.BAR_ON;
			if (mod.isLocked) {
				barBg = UColor.darken(activeColor, 0.25f);
			} else if (mod.isEnabled) {
				barBg = activeColor;
			} else {
				if (hov) {
					int curAlpha = UColor.getAlpha(UIColors.TAB_BG);
					int newAlpha = Math.min(255, Math.max(curAlpha + 20, (int)(curAlpha * 1.3f)));
					barBg = UColor.withAlpha(UIColors.TAB_BG, newAlpha);
				} else {
					barBg = UIColors.TAB_BG;
				}
			}

			SkijaRenderer.rect(x, y, width, height - BAR_H, topBg, 12, 12, 0, 0);
			SkijaRenderer.rect(x, y + height - BAR_H, width, BAR_H, barBg, 0, 0, 12, 12);

			float midX = x + width / 2f;
			float topH = height - BAR_H;

			Image iconImg = null;
			if (mod.icon != null && !mod.icon.isEmpty()) {
				if (mod.icon.startsWith("/") || mod.icon.startsWith("assets/") || mod.icon.endsWith(".png")) {
					iconImg = LucentResourceManager.modIconsMap.get(mod.name);
				}
			}

			if (iconImg != null) {
				SkijaRenderer.image(iconImg, midX - 22f, y + (topH - 44f) / 2f, 44f, 44f);
			} else if (mod.icon != null && !mod.icon.isEmpty() && !mod.icon.startsWith("/") && !mod.icon.startsWith("assets/") && !mod.icon.endsWith(".png")) {
				float is = 48f;
				SkijaRenderer.text(mod.icon, midX - is / 2f, y + (topH - is) / 2f + 2f, Fonts.MATERIAL_ICONS_ROUND, UIColors.PURE_WHITE, is);
			} else {
				String translatedName = L10n.translate(mod.name);
				float initialW = SkijaRenderer.textWidth(translatedName, Fonts.PRETENDARD_SEMIBOLD, 20f);
				SkijaRenderer.text(translatedName, midX - initialW/2, y + (topH - 20) / 2, Fonts.PRETENDARD_SEMIBOLD, 0xFFFFFFFF, 20);
			}

			float barTop  = y + height - BAR_H;
			int barFg = mod.isEnabled ? UIColors.getContrastText(barBg) : UIColors.PURE_WHITE;
			int barDiv = mod.isEnabled ? UIColors.getContrastDivider(barBg) : 0x33FFFFFF;

			SkijaRenderer.text(L10n.translate(mod.name), x + 12f, barTop + 8f, Fonts.PRETENDARD_MEDIUM, barFg, 14f);

			float divX = x + width - 36f;
			SkijaRenderer.rect(divX, barTop + 6f, 1, BAR_H - 12f, barDiv, 0f);

			SkijaRenderer.text(ICON_SETTINGS, divX + 10f, barTop + 7f, Fonts.MATERIAL_ICONS_ROUND, barFg, 16f);

			// Favorite Heart Icon (top-right)
			String heartIcon = mod.isFavorite ? ICON_FAVORITE : ICON_FAVORITE_BORDER;
			int heartColor = mod.isFavorite ? 0xFFFF4B4B : (hov ? UIColors.withAlpha(UIColors.PURE_WHITE, 200) : UIColors.withAlpha(UIColors.PURE_WHITE, 100));
			float is = 18f;
			SkijaRenderer.text(heartIcon, x + width - is - (is * 0.5f), y + (is * 0.5f), Fonts.MATERIAL_ICONS_ROUND, heartColor, is);
		}

		@Override
		public boolean mouseClicked(double mx, double my, int btn) {
			if (btn == 0 && mx >= x && mx <= x + width && my >= y && my <= y + height) {
				if (mx >= x + width - 30 && my <= y + 30) {
					mod.isFavorite = !mod.isFavorite;
					moduleManager.saveConfigs();
					refreshUI(true);
					return true;
				}
				if (mod.isLocked || (mx >= x + width - 36 && my >= y + height - BAR_H)) {
					pushNav("Mods", mod, currentCategory);
				} else {
					mod.isEnabled = !mod.isEnabled;
					moduleManager.saveConfigs();
				}
				return true;
			}
			return false;
		}

	}

	private class ProfileHeaderWidget extends UIWidget {

		private final TextBox input;
		private final ActionButton createBtn;

		public ProfileHeaderWidget(int x, int y, int w) {
			super(x, y, w, 44);
			this.input = new TextBox(x, y, w - 110, 38, "");
			this.createBtn = new ActionButton(x + w - 100, y, 100, 38, "Create");
			this.createBtn.setOnClick(this::handleCreate);
		}

		private void handleCreate() {
			String name = input.getValue().trim();
			if (!name.isEmpty()) {
				moduleManager.createProfile(name);
				moduleManager.setCurrentProfile(name);
				input.setValue("");
				refreshUI();
			}
		}

		@Override
		protected void renderWidget(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
			input.render(graphics, mx, my, delta);
			createBtn.render(graphics, mx, my, delta);
		}

		@Override
		public boolean mouseClicked(double mx, double my, int btn) {
			return input.mouseClicked(mx, my - scrollOffset, btn) || createBtn.mouseClicked(mx, my - scrollOffset, btn);
		}

		@Override
		public boolean keyPressed(int key, int scancode, int mods) {
			if (input.isFocused() && (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER)) {
				handleCreate();
				return true;
			}
			return input.keyPressed(key, scancode, mods);
		}

		@Override
		public boolean charTyped(char chr, int mods) {
			return input.charTyped(chr, mods);
		}

	}

	private class ProfileCardWidget extends UIWidget {

		private String profileName;
		private final boolean active;
		private static final int BAR_H = 34;
		private boolean editing = false;
		private final TextBox renameBox;

		public ProfileCardWidget(int x, int y, int w, int h, String name, boolean active) {
			super(x, y, w, h);
			this.profileName = name;
			this.active = active;
			this.renameBox = new TextBox(x + 10, y + (h - BAR_H) / 2 - 15, w - 20, 30, name);
			this.renameBox.setFocused(false);
			this.renameBox.setVisible(false);
		}

		@Override
		protected void renderWidget(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
			boolean hov = isMouseOver(mx, my);

			int topBg = hov ? UIColors.CARD_HOVER : UIColors.CARD_BG;
			int barBg;
			if (active) {
				barBg = UIColors.ACCENT_BLUE;
			} else {
				if (hov) {
					int curAlpha = UColor.getAlpha(UIColors.TAB_BG);
					int newAlpha = Math.min(255, Math.max(curAlpha + 20, (int)(curAlpha * 1.3f)));
					barBg = UColor.withAlpha(UIColors.TAB_BG, newAlpha);
				} else {
					barBg = UIColors.TAB_BG;
				}
			}

			// Backgrounds
			SkijaRenderer.rect(x, y, width, height - BAR_H, topBg, 12, 12, 0, 0);
			SkijaRenderer.rect(x, y + height - BAR_H, width, BAR_H, barBg, 0, 0, 12, 12);

			if (editing) {
				renameBox.render(graphics, mx, my, delta);
			} else {
				float fontSize = 20f;
				float tw = SkijaRenderer.textWidth(profileName, Fonts.PRETENDARD_SEMIBOLD, fontSize);
				SkijaRenderer.text(profileName, x + (width - tw) / 2f, y + (height - BAR_H) / 2f - fontSize / 2f, Fonts.PRETENDARD_SEMIBOLD, UIColors.TEXT_PRIMARY, fontSize);
			}

			// Footer Content (Split into two halves)
			float barTop = y + height - BAR_H;
			float midX = x + width / 2f;
			float iconS = 16f;

			if (!editing) {
				int barFg = active ? UIColors.getContrastText(barBg) : UIColors.PURE_WHITE;
				int barDiv = active ? UIColors.getContrastDivider(barBg) : 0x33FFFFFF;

				if (profileName.equals("default")) {
					// No divider, center Edit icon
					boolean hovEdit = mx > x && mx < x + width && my > barTop && my < barTop + BAR_H;
					int col = hovEdit ? barFg : UIColors.withAlpha(barFg, 160);
					SkijaRenderer.text(ICON_EDIT, midX - (iconS / 2f), barTop + 9f, Fonts.MATERIAL_ICONS_ROUND, col, iconS);
				} else {
					// Divider line
					SkijaRenderer.rect(midX - 0.5f, barTop + 6f, 1f, BAR_H - 12f, barDiv, 0f);

					// Left Half: Edit
					boolean hovEdit = mx > x && mx < midX && my > barTop && my < barTop + BAR_H;
					int colEdit = hovEdit ? barFg : UIColors.withAlpha(barFg, 160);
					SkijaRenderer.text(ICON_EDIT, x + (width / 4f) - (iconS / 2f), barTop + 9f, Fonts.MATERIAL_ICONS_ROUND, colEdit, iconS);

					// Right Half: Delete
					boolean hovDel = mx > midX && mx < x + width && my > barTop && my < barTop + BAR_H;
					int colDel = hovDel ? barFg : UIColors.withAlpha(barFg, 160);
					SkijaRenderer.text(ICON_DELETE, x + (3 * width / 4f) - (iconS / 2f), barTop + 9f, Fonts.MATERIAL_ICONS_ROUND, colDel, iconS);
				}
			}

			SkijaRenderer.outlineRect(x, y, width, height, 1.5f, active ? UIColors.ACCENT_BLUE : UIColors.ITEM_BORDER, 12f);
		}

		@Override
		public boolean mouseClicked(double mx, double my, int btn) {
			if (editing) {
				if (renameBox.mouseClicked(mx, my, btn)) return true;
				if (btn == 0 && !isMouseOver(mx, my)) { finishEditing(); return true; }
				return false;
			}

			if (btn == 0 && isMouseOver(mx, my)) {
				float barTop = y + height - BAR_H;
				float midX = x + width / 2f;

				if (my > barTop && !editing) {
					if (profileName.equals("default")) {
						// Entire bar click (Edit)
						editing = true;
						renameBox.setVisible(true);
						renameBox.setFocused(true);
						return true;
					} else {
						// Left half click (Edit)
						if (mx < midX) {
							editing = true;
							renameBox.setVisible(true);
							renameBox.setFocused(true);
							return true;
						}
						// Right half click (Delete)
						if (mx >= midX) {
							moduleManager.deleteProfile(profileName);
							refreshUI();
							return true;
						}
					}
				}

				if (!active) {
					moduleManager.setCurrentProfile(profileName);
					refreshUI();
					return true;
				}
			}
			return false;
		}

		@Override
		public boolean keyPressed(int key, int scancode, int mods) {
			if (editing) {
				if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) { finishEditing(); return true; }
				if (key == InputConstants.KEY_ESCAPE) { editing = false; renameBox.setVisible(false); return true; }
				return renameBox.keyPressed(key, scancode, mods);
			}
			return false;
		}

		@Override
		public boolean charTyped(char chr, int mods) {
			return editing && renameBox.charTyped(chr, mods);
		}

		private void finishEditing() {
			String newName = renameBox.getValue().trim();
			if (!newName.isEmpty() && !newName.equals(profileName)) {
				moduleManager.renameProfile(profileName, newName);
				profileName = newName;
			}
			editing = false;
			renameBox.setVisible(false);
			refreshUI();
		}

	}

	private class ThemeCardWidget extends UIWidget {

		private final LucentTheme theme;
		private float hoverAnim = 0f;

		public ThemeCardWidget(int x, int y, int w, int h, LucentTheme theme) {
			super(x, y, w, h);
			this.theme = theme;
		}

		@Override
		protected void renderWidget(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
			hoverAnim = UAnimation.stepProgress(hoverAnim, hovered, 12f, delta);
			boolean current = ThemeManager.currentTheme == theme;

			// Glow/Shadow effect on hover
			if (hoverAnim > 0) {
				SkijaRenderer.rect(x - hoverAnim * 2, y - hoverAnim * 2, width + hoverAnim * 4, height + hoverAnim * 4, UColor.withAlpha(theme.accent, (int)(hoverAnim * 25)), 14f);
			}

			// Main Background
			SkijaRenderer.rect(x, y, width, height, theme.itemBg, 12f);
			if (hoverAnim > 0) {
				int targetHover = UColor.withAlpha(theme.itemHover, (int)(hoverAnim * UColor.getAlpha(theme.itemHover)));
				SkijaRenderer.rect(x, y, width, height, targetHover, 12f);
			}

			// Theme name
			SkijaRenderer.text(theme.name, x + 15, y + 18, Fonts.PRETENDARD_SEMIBOLD, theme.textPrimary, 15f);

			// Palette Preview circles
			float size = 10f;
			float gap = 6f;
			float px = x + 15;
			float py = y + height - 20;

			int[] colors = { theme.accent, theme.textPrimary, theme.sidebarBg, theme.winBg };
			for (int i = 0; i < colors.length; i++) {
				SkijaRenderer.circle(px + i * (size + gap), py, size / 2f, colors[i]);
				SkijaRenderer.outlineCircle(px + i * (size + gap), py, size / 2f + 1, 0.5f, theme.itemBorder);
			}

			// Active Indicator
			if (current) {
				SkijaRenderer.circle(x + width - 20, y + 20, 5, theme.accent);
				SkijaRenderer.outlineCircle(x + width - 20, y + 20, 7, 1, theme.accent);
			}

			// Border
			SkijaRenderer.outlineRect(x, y, width, height, 1.5f, current ? theme.accent : theme.itemBorder, 12f);
		}

		@Override
		public boolean mouseClicked(double mx, double my, int btn) {
			if (btn == 0 && isMouseOver(mx, my)) {
				applyTheme(theme);
				return true;
			}
			return false;
		}

	}

	private class SettingRowWidget extends UIWidget {

		private final String label, description;
		private final List<DescriptionRun> descriptionRuns = new ArrayList<>();
		private float descriptionWidth = -1;
		private float descriptionFontSize;
		private int descriptionColor;
		private int descriptionFontRevision = -1;

		private record DescriptionRun(String text, float x, float y, int color) {}

		public SettingRowWidget(int x, int y, int w, int h, String label, String desc) {
			super(x, y, w, h);
			this.label       = label;
			this.description = desc;
		}

		@Override
		protected void renderWidget(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
			boolean hov = mx >= x && mx <= x + width && my >= y && my <= y + height;
			SkijaRenderer.rect(x, y, width, height, hov ? UIColors.CARD_HOVER : UIColors.CARD_BG, 8f);
			SkijaRenderer.outlineRect(x, y, width, height, 1, UIColors.ITEM_BORDER, 8f);
			SkijaRenderer.text(label, x + 16, y + 17, Fonts.PRETENDARD_SEMIBOLD, UIColors.TEXT_PRIMARY, 16f);
			renderDescription(description, x + 16, y + 41, width - 32 - 110, 13f);
		}

		private void renderDescription(String text, float sx, float sy, float maxW, float fontSize) {
			if (text == null || text.isEmpty()) return;
			int revision = Fonts.getRevision();
			if (descriptionWidth != maxW || descriptionFontSize != fontSize
					|| descriptionColor != UIColors.TEXT_SECONDARY || descriptionFontRevision != revision) {
				descriptionRuns.clear();
				descriptionWidth = maxW;
				descriptionFontSize = fontSize;
				descriptionColor = UIColors.TEXT_SECONDARY;
				descriptionFontRevision = revision;
				String processed = text.replace("&&", "\u0001");
				float lineH = fontSize + 3f;
				float lineY = 0;
				for (String line : processed.split("\\n", -1)) {
					lineY = renderColorLine(line, 0, lineY, maxW, fontSize, lineH, descriptionColor);
				}
			}
			for (DescriptionRun run : descriptionRuns) {
				SkijaRenderer.text(run.text(), sx + run.x(), sy + run.y(), Fonts.PRETENDARD_LIGHT, run.color(), fontSize);
			}
		}

		private float renderColorLine(String line, float sx, float sy, float maxW, float fontSize, float lineH, int defaultColor) {
			float currentX = sx;
			float currentY = sy;
			StringBuilder lineBuffer = new StringBuilder();
			int lineColor = defaultColor;

			for (ColorSegment seg : parseSegments(line, defaultColor)) {
				String segText = seg.text.replace("\u0001", "&");
				for (int i = 0; i < segText.length(); i++) {
					char ch = segText.charAt(i);
					lineBuffer.append(ch);
					float w = SkijaRenderer.textWidth(lineBuffer.toString(), Fonts.PRETENDARD_LIGHT, fontSize);
					if (w > maxW && lineBuffer.length() > 1) {
						lineBuffer.deleteCharAt(lineBuffer.length() - 1);
						i--;
						descriptionRuns.add(new DescriptionRun(lineBuffer.toString(), currentX, currentY, lineColor));
						currentX = sx;
						currentY += lineH;
						lineBuffer.setLength(0);
					}
				}
				if (lineBuffer.length() > 0) {
					descriptionRuns.add(new DescriptionRun(lineBuffer.toString(), currentX, currentY, seg.color));
					currentX += SkijaRenderer.textWidth(lineBuffer.toString(), Fonts.PRETENDARD_LIGHT, fontSize);
					lineColor = seg.color;
					lineBuffer.setLength(0);
				}
			}
			if (lineBuffer.length() > 0) {
				descriptionRuns.add(new DescriptionRun(lineBuffer.toString(), currentX, currentY, lineColor));
				currentX += SkijaRenderer.textWidth(lineBuffer.toString(), Fonts.PRETENDARD_LIGHT, fontSize);
			}
			return currentY + lineH;
		}

		private List<ColorSegment> parseSegments(String line, int defaultColor) {
			List<ColorSegment> segs = new ArrayList<>();
			int color = defaultColor;
			StringBuilder buf = new StringBuilder();
			for (int i = 0; i < line.length(); i++) {
				char c = line.charAt(i);
				if (c == '&' && i + 1 < line.length()) {
					char next = line.charAt(i + 1);
					if (next == '&') {
						// &&  → literal &
						buf.append('\u0001'); // placeholder
						i++;
						continue;
					}
					int newColor = colorCodeToARGB(next, defaultColor);
					if (newColor != -1) {
						if (buf.length() > 0) { segs.add(new ColorSegment(buf.toString(), color)); buf.setLength(0); }
						color = newColor;
						i++;
						continue;
					}
				}
				buf.append(c);
			}
			if (buf.length() > 0) segs.add(new ColorSegment(buf.toString(), color));
			return segs;
		}

		private int colorCodeToARGB(char code, int defaultColor) {
			return switch (Character.toLowerCase(code)) {
				case '0' -> 0xFF000000;
				case '1' -> 0xFF0000AA;
				case '2' -> 0xFF00AA00;
				case '3' -> 0xFF00AAAA;
				case '4' -> 0xFFAA0000;
				case '5' -> 0xFFAA00AA;
				case '6' -> 0xFFFFAA00;
				case '7' -> 0xFFAAAAAA;
				case '8' -> 0xFF555555;
				case '9' -> 0xFF5555FF;
				case 'a' -> 0xFF55FF55;
				case 'b' -> 0xFF55FFFF;
				case 'c' -> 0xFFFF5555;
				case 'd' -> 0xFFFF55FF;
				case 'e' -> 0xFFFFFF55;
				case 'f' -> 0xFFFFFFFF;
				case 'r' -> defaultColor;
				default -> -1; // not a color code
			};
		}

	}

	@Override
	public void onClose() {
		if (LucentConfig.openAnimation && !closing) {
			closing = true;
			closeStartTime = System.currentTimeMillis();
		} else super.onClose();
	}

	@Override
	public void removed() {
		super.removed();
		try {
			Minecraft.getInstance().textInputManager().stopTextInput();
		} catch (Exception ignored) {}
		if (moduleManager != null) moduleManager.saveConfigs();
		Lucent.config.saveGlobalConfig();
	}

	private boolean hasHudPreview() {
		return currentSidebarPage.equals("Mods")
				&& currentModSettings != null
				&& currentModSettings.hudmod
				&& !LucentAPI.getHUDManager().getHUDsByModule(currentModSettings.getClass()).isEmpty();
	}

	private void recalculateLayout() {
		float standardScale = SkijaRenderer.getStandardGuiScale();
		float screenW = UDisplay.getScreenWidth() / standardScale;
		float screenH = UDisplay.getScreenHeight() / standardScale;

		boolean showPreview = hasHudPreview();
		float totalW = showPreview ? (WINDOW_W + PREVIEW_GAP + PREVIEW_W) : WINDOW_W;

		float pad = 40f;
		float scaleX = (screenW - pad) / totalW;
		float scaleY = (screenH - pad) / WINDOW_H;
		float autoFit = Math.min(1.0f, Math.min(scaleX, scaleY));

		uiScale = autoFit * LucentConfig.uiScale;

		float virtScreenW = screenW / uiScale;
		float virtScreenH = screenH / uiScale;

		winX = (int)((virtScreenW - totalW) / 2f);
		winY = (int)((virtScreenH - WINDOW_H) / 2f);

		contentX = winX + SIDEBAR_W;
		contentY = winY + TOPBAR_H;
		contentW = WINDOW_W - SIDEBAR_W;
		contentH = WINDOW_H - TOPBAR_H;

		previewX = winX + WINDOW_W + PREVIEW_GAP;
		previewY = winY;
		previewW = PREVIEW_W;
		previewH = WINDOW_H;

		if (searchField != null) {
			int bw = 200, bh = 32;
			searchField.setX(winX + WINDOW_W - bw - PAD);
			searchField.setY(winY + (TOPBAR_H - bh) / 2);
		}
	}

	@Override
	protected void init() {
		super.init();

		ModManager.cleanupUnusedProfiles();
		Lucent.config.loadGlobalConfig();
		lastScreenWidth = UDisplay.getScreenWidth();
		lastScreenHeight = UDisplay.getScreenHeight();

		LucentResourceManager.loadLucentIcons();

		recalculateLayout();

		int bw = 200, bh = 32;
		int bx = winX + WINDOW_W - bw - PAD;
		int by = winY + (TOPBAR_H - bh) / 2;

		searchField = new EditBox(font, bx, by, bw, bh, Component.literal("Search"));
		searchField.setMaxLength(64);
		searchField.setBordered(false);
		addWidget(searchField);
		searchField.setFocused(false);
		searchField.visible = false;

		refreshUI(true);
		scrollOffset = UAnimation.clamp(scrollOffset, 0, maxScroll);

		// initialMod가 있으면 해당 모듈 세부설정으로 바로 진입
		if (initialMod != null) {
			pushNav("Mods", initialMod, "All");
			initialMod = null;
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
		if (Lucent.preview) {
			URender.drawImage(graphics, Lucent.PREVIEW_BACKGROUND, 0, 0, width, height);
		}
		float alpha = LucentConfig.openAnimation ? openAnimationProgress : 1f;
		if (LucentConfig.uiBlur) {
			graphics.fill(0, 0, width, height, UIColors.withAlpha(0x25000000, (int)(20 * alpha))); 
			super.extractBackground(graphics, mx, my, delta);
		} else graphics.fill(0, 0, width, height, UIColors.withAlpha(0x80000000, (int)(80 * alpha)));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
		if (startTime == -1L) startTime = System.currentTimeMillis();

		int currentW = UDisplay.getScreenWidth();
		int currentH = UDisplay.getScreenHeight();
		if (currentW > 0 && currentH > 0 && (currentW != lastScreenWidth || currentH != lastScreenHeight)) {
			this.resize(this.minecraft.getWindow().getGuiScaledWidth(), this.minecraft.getWindow().getGuiScaledHeight());
		}

		if (LucentConfig.openAnimation) {
			if (closing) {
				if (closeStartTime == -1L) closeStartTime = System.currentTimeMillis();
				float elapsed = (float)(System.currentTimeMillis() - closeStartTime);
				openAnimationProgress = 1f - Math.min(1f, elapsed / 300f);
				if (openAnimationProgress <= 0f) {
					super.onClose();
					return;
				}
			} else {
				float elapsed = (float)(System.currentTimeMillis() - startTime);
				openAnimationProgress = Math.min(1f, elapsed / 400f);
			}
		} else {
			openAnimationProgress = 1f;
			if (closing) {
				super.onClose();
				return;
			}
		}

		if (searchField != null) {
			boolean showSearch = currentSidebarPage.equals("Mods");

			if (searchField.visible != showSearch) searchField.visible = showSearch;
			if (!searchField.getValue().equals(lastSearchQuery)) {
				lastSearchQuery = searchField.getValue();
				if (showSearch) refreshUI();
			}
		}

		SkijaRenderer.draw(graphics, 0, 0, width, height, () -> {
			float gs  = SkijaRenderer.getStandardGuiScale();
			float smx = UMouse.getSkijaScaledX(uiScale);
			float smy = UMouse.getSkijaScaledY(uiScale);

			SkijaRenderer.push();

			// Apply Animation
			if (LucentConfig.openAnimation) {
				float ease = UAnimation.Easing.spring(openAnimationProgress);
				float animCx = UDisplay.getScreenWidth() / 2f;
				float animCy = UDisplay.getScreenHeight() / 2f;
				SkijaRenderer.translate(animCx, animCy);
				SkijaRenderer.scale(0.9f + 0.1f * ease, 0.9f + 0.1f * ease);
				SkijaRenderer.translate(-animCx, -animCy);
				SkijaRenderer.globalAlpha(UAnimation.clamp(openAnimationProgress * 1.5f, 0f, 1f));
			}
			SkijaRenderer.scale(gs * uiScale, gs * uiScale);

			drawFrame();
			if (hasHudPreview()) renderHudPreviewPanel(graphics);
			renderSidebar();
			renderTopBar();

			if (currentSidebarPage.equals("Mods")) {
				renderSearchBarBg();
				if (currentModSettings == null) renderCategoryTabs();
			} 

			SkijaRenderer.pushScissor(contentX - 2, scissorY - 2, contentW - SCROLLBAR_W - 2, scissorH + 4);
			if (currentSidebarPage.equals("Mods") && currentModSettings != null) renderSettingsHeader();

			SkijaRenderer.push();
			SkijaRenderer.translate(0, (float) -scrollOffset);
			for (UIWidget w : widgets) {
				float wy = w.getY() - (float) scrollOffset;
				if (wy + w.getHeight() < scissorY - 20 || wy > scissorY + scissorH + 20) continue;
				w.render(graphics, (int) smx, (int) (smy + scrollOffset), delta);
			}
			for (UIWidget w : overlayWidgets) {
				if (shouldSkipOverlay(w)) {
					float wy = w.getY() - (float) scrollOffset;
					if (wy + w.getHeight() < scissorY - 20 || wy > scissorY + scissorH + 20) continue;
					w.render(graphics, (int) smx, (int) (smy + scrollOffset), delta);
				}
			}
			SkijaRenderer.pop();
			SkijaRenderer.popScissor();

			if (maxScroll > 0) renderScrollbar(smx, smy);

			// For OPEN overlays, render them without scissor so dropdown is visible
			for (UIWidget w : overlayWidgets) {
				if (!shouldSkipOverlay(w)) {
					int oy = w.getY();
					w.setPosition(w.getX(), (int)(oy - scrollOffset));
					w.render(graphics, (int) smx, (int) smy, delta);
					w.renderOverlay(graphics, (int) smx, (int) smy, delta);
					w.setPosition(w.getX(), oy);
				}
			}

			SkijaRenderer.pop();
		});

		if (hasHudPreview()) renderMinecraftHudPreviews(graphics);

		super.extractRenderState(graphics, mx, my, delta);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
		float mx = UMouse.getSkijaScaledX(uiScale);
		float my = UMouse.getSkijaScaledY(uiScale);
		int btn  = UMouse.getButton(event);

		// KeyBindButton이 대기 중일 때 모든 클릭을 가로챔
		for (UIWidget w : widgets) {
			if (w instanceof KeyBindButton kbb && kbb.isWaiting()) {
				if (kbb.mouseClicked(mx, my + scrollOffset, btn)) return true;
			}
		}
		for (UIWidget w : overlayWidgets) {
			if (w instanceof KeyBindButton kbb && kbb.isWaiting()) {
				if (kbb.mouseClicked(mx, my + scrollOffset, btn)) return true;
			}
		}

		// 활성화된 오버레이 위젯(ColorPicker 등)이 있으면 클릭 이벤트를 최우선 전달하여 가로챔
		for (UIWidget w : overlayWidgets) {
			if (!shouldSkipOverlay(w)) {
				if (w.mouseClicked(mx, my + scrollOffset, btn)) return true;
			}
		}

		if (btn == 0 && isScrollbarHit(mx, my)) {
			scrollbarDragging = true;
			scrollOffset = scrollbarThumbOffset(my);
			categoryScrollMap.put(getNavKey(), scrollOffset);
			return true;
		}

		if (currentSidebarPage.equals("Mods") && searchField != null && searchField.visible) {
			int bw = 200, bh = 32;
			int bx = winX + WINDOW_W - bw - PAD;
			int by = winY + (TOPBAR_H - bh) / 2;
			boolean hit = (mx >= bx && mx <= bx + bw && my >= by && my <= by + bh);
			if (hit != searchFocused) {
				searchFocused = hit;
				searchField.setFocused(hit);
				if (hit) this.setFocused(searchField);
				else if (this.getFocused() == searchField) this.setFocused(null);
			}
			if (hit) return true;
		}



		if (mx >= contentX && mx <= contentX + contentW && my >= scissorY && my <= scissorY + scissorH) {
			for (UIWidget w : widgets) {
				if (w.mouseClicked(mx, my + scrollOffset, btn)) return true;
			}
			for (UIWidget w : overlayWidgets) {
				if (shouldSkipOverlay(w) && w.mouseClicked(mx, my + scrollOffset, btn)) return true;
			}
		}

		float bx = winX + SIDEBAR_W + PAD;
		float cy = winY + TOPBAR_H / 2f;

		// Back button ←
		if (mx >= bx - 4 && mx <= bx + 20 && my >= cy - 20 && my <= cy + 10) {
			if (!history.isEmpty()) {
				goBack();
				return true;
			}
		}
		// Forward button →
		if (mx >= bx + 28 && mx <= bx + 52 && my >= cy - 20 && my <= cy + 10) {
			if (!forwardHistory.isEmpty()) {
				goForward();
				return true;
			}
		}

		if (currentSidebarPage.equals("Mods") && currentModSettings == null) {
			float catX = winX + SIDEBAR_W + PAD;
			float catY = winY + TOPBAR_H;

			for (String cat : getCategories()) {
				float tw = SkijaRenderer.textWidth(L10n.translate(cat), Fonts.PRETENDARD_MEDIUM, 13f);
				int tabW = (int)(tw + 32);
				if (mx >= catX && mx <= catX + tabW && my >= catY && my <= catY + 28f) {
					if (!currentCategory.equals(cat)) {
						categoryScrollMap.put(getNavKey(), scrollOffset);
						currentCategory = cat;
						scrollOffset = categoryScrollMap.getOrDefault(getNavKey(), 0.0);
						refreshUI(true);
					}
					return true;
				}
				catX += tabW + 8;
			}
		}

		if (mx >= winX && mx <= winX + SIDEBAR_W) {
			int sy = winY + 96;
			String[] pages = {"Mods", "Profiles", "Themes", "Preferences"};
			int sy3 = sy + 36 + 36 + 32;
			int[] ys = {sy, sy + 36, sy3, sy3 + 36};

			for (int i = 0; i < pages.length; i++) {
				int ty = ys[i];
				if (mx >= winX + 16 && mx <= winX + SIDEBAR_W - 16 && my >= ty && my <= ty + 36) {
					String targetPage = pages[i];
					if (!currentSidebarPage.equals(targetPage) || (targetPage.equals("Mods") && currentModSettings != null)) {
						pushNav(targetPage, null, "All");
						return true;
					}
				}
			}

			float editHudY = winY + WINDOW_H - 100;
			if (mx >= winX + 16 && mx <= winX + SIDEBAR_W - 16 && my >= editHudY && my <= editHudY + 36) {
				this.onClose();
				minecraft.setScreenAndShow(new EditHUDScreen(moduleManager));
				return true;
			}

			float closeY = winY + WINDOW_H - 100 + 38;
			if (mx >= winX + 16 && mx <= winX + SIDEBAR_W - 16 && my >= closeY && my <= closeY + 36) {
				this.onClose();
				return true;
			}
		}

		return super.mouseClicked(event, isDoubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double mouseX, double mouseY) {
		float mx = UMouse.getSkijaScaledX(uiScale), my = UMouse.getSkijaScaledY(uiScale);
		int btn  = UMouse.getButton(event);

		if (scrollbarDragging && btn == 0) {
			scrollOffset = scrollbarThumbOffset(my);
			categoryScrollMap.put(getNavKey(), scrollOffset);
			return true;
		}

		for (UIWidget w : overlayWidgets) {
			if (!shouldSkipOverlay(w) && w.mouseDragged(mx, my + scrollOffset, btn, event.x(), event.y())) return true;
		}

		for (UIWidget w : widgets) {
			if (w.mouseDragged(mx, my + scrollOffset, btn, event.x(), event.y())) return true;
		}
		for (UIWidget w : overlayWidgets) {
			if (shouldSkipOverlay(w) && w.mouseDragged(mx, my + scrollOffset, btn, event.x(), event.y())) return true;
		}

		return super.mouseDragged(event, mouseX, mouseY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		scrollbarDragging = false;
		float mx = UMouse.getSkijaScaledX(uiScale), my = UMouse.getSkijaScaledY(uiScale);
		int btn  = UMouse.getButton(event);

		for (UIWidget w : overlayWidgets) {
			if (!shouldSkipOverlay(w)) {
				if (w.mouseReleased(mx, my + scrollOffset, btn)) return true;
			}
		}

		for (UIWidget w : widgets) {
			if (w.mouseReleased(mx, my + scrollOffset, btn)) return true;
		}
		for (UIWidget w : overlayWidgets) {
			if (shouldSkipOverlay(w) && w.mouseReleased(mx, my + scrollOffset, btn)) return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double hAmt, double vAmt) {
		float mx = UMouse.getSkijaScaledX(uiScale), my = UMouse.getSkijaScaledY(uiScale);

		for (UIWidget w : overlayWidgets) {
			if (!shouldSkipOverlay(w)) {
				if (w.mouseScrolled(mx, my + scrollOffset, hAmt, vAmt)) return true;
			}
		}

		if (mx >= contentX && mx <= contentX + contentW && my >= scissorY && my <= scissorY + scissorH) {
			for (UIWidget w : overlayWidgets) {
				if (shouldSkipOverlay(w)) {
					if (w.mouseScrolled(mx, my + scrollOffset, hAmt, vAmt)) return true;
				}
			}

			for (UIWidget w : overlayWidgets) {
				if (w instanceof ColorPickerButton cp && cp.isPickerOpen()) return true;
			}

			scrollOffset -= vAmt * 36;
			scrollOffset  = UAnimation.clamp(scrollOffset, 0, maxScroll);
			categoryScrollMap.put(getNavKey(), scrollOffset);
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, hAmt, vAmt);
	}

	@Override
	public boolean keyPressed(KeyEvent input) {
		int key = input.key();

		// waiting 상태인 KeyBindButton에게 먼저 이벤트를 전달
		for (UIWidget w : widgets) {
			if (w instanceof KeyBindButton kbb && kbb.isWaiting()) {
				if (kbb.keyPressed(key, 0, input.modifiers())) return true;
			}
		}
		for (UIWidget w : overlayWidgets) {
			if (w instanceof KeyBindButton kbb && kbb.isWaiting()) {
				if (kbb.keyPressed(key, 0, input.modifiers())) return true;
			}
		}

		if (key == InputConstants.KEY_ESCAPE) {
			this.onClose();
			return true;
		}

//		if (key == InputConstants.KEY_TAB || key == InputConstants.KEY_LEFT) {
//			if (!history.isEmpty()) goBack();
//			return true;
//		}
//
//		if (key == InputConstants.KEY_RIGHT) {
//			if (!forwardHistory.isEmpty()) goForward();
//			return true;
//		}

		for (UIWidget w : widgets) {
			if (w.keyPressed(key, 0, input.modifiers())) return true;
		}
		for (UIWidget w : overlayWidgets) {
			if (!shouldSkipOverlay(w) && w.keyPressed(key, 0, input.modifiers())) return true;
		}
		return super.keyPressed(input);
	}

	@Override
	public boolean keyReleased(KeyEvent input) {
		int key = input.key();

		for (UIWidget w : widgets) {
			if (w instanceof KeyBindButton kbb && kbb.isWaiting()) {
				if (kbb.keyReleased(key, 0, input.modifiers())) return true;
			}
		}
		for (UIWidget w : overlayWidgets) {
			if (w instanceof KeyBindButton kbb && kbb.isWaiting()) {
				if (kbb.keyReleased(key, 0, input.modifiers())) return true;
			}
		}

		for (UIWidget w : widgets) {
			if (w.keyReleased(key, 0, input.modifiers())) return true;
		}
		for (UIWidget w : overlayWidgets) {
			if (!shouldSkipOverlay(w) && w.keyReleased(key, 0, input.modifiers())) return true;
		}

		return super.keyReleased(input);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		for (UIWidget w : widgets) {
			if (w.charTyped((char) event.codepoint(), 0)) return true;
		}
		for (UIWidget w : overlayWidgets) {
			if (!shouldSkipOverlay(w) && w.charTyped((char) event.codepoint(), 0)) return true;
		}
		return super.charTyped(event);
	}

	private void refreshUI() {
		refreshUI(false);
	}

	private void refreshUI(boolean keepScroll) {
		// Save animation states
		for (UIWidget w : widgets) {
			if (w instanceof ToggleButton tb && tb.getId() != null) {
				toggleAnimCache.put(tb.getId(), tb.getAnimProgress());
			}
		}

		widgets.clear();
		overlayWidgets.clear();
		if (!keepScroll) scrollOffset = 0;

		if (currentSidebarPage.equals("Mods")) {
			if (currentModSettings == null) buildMainWidgets();
			else buildSettingsWidgets();
		}
		else if (currentSidebarPage.equals("Themes")) buildThemesWidgets();
		else if (currentSidebarPage.equals("Profiles")) buildProfilesWidgets();
		else if (currentSidebarPage.equals("Preferences")) buildPreferencesWidgets();
		else buildPlaceholderWidgets(currentSidebarPage);
	}

	public void applyTheme(LucentTheme theme) {
		ThemeManager.applyTheme(theme);
		if (searchField != null) {
			searchField.setTextColor(UIColors.TEXT_PRIMARY);
			searchField.setTextColorUneditable(UIColors.TEXT_SECONDARY);
		}
		moduleManager.saveConfigs();
	}

	private void pushNav(String page, Mod mod, String cat) {
		if (currentSidebarPage.equals("Mods")) moduleManager.saveConfigs();
		Lucent.config.saveGlobalConfig();

		categoryScrollMap.put(getNavKey(), scrollOffset);

		NavState current = new NavState(currentSidebarPage, currentModSettings, currentCategory, scrollOffset);
		if (history.isEmpty() || !isSameState(history.peek(), current)) history.push(current);

		forwardHistory.clear();
		currentSidebarPage = page;
		currentModSettings = mod;
		if (mod != null && searchField != null) {
			searchField.setValue("");
			lastSearchQuery = "";
		}
		currentCategory = cat;
		scrollOffset = categoryScrollMap.getOrDefault(getNavKey(), 0.0);

		if (page.equals("Mods")) moduleManager.loadConfigs();
		if (page.equals("Preferences")) Lucent.config.loadGlobalConfig();

		recalculateLayout();
		refreshUI(true);
	}

	private boolean isSameState(NavState a, NavState b) {
		if (a == null || b == null) return a == b;
		return Objects.equals(a.page, b.page) && a.mod == b.mod && Objects.equals(a.category, b.category);
	}

	private void goBack() {
		if (history.isEmpty()) return;

		if (currentSidebarPage.equals("Mods")) moduleManager.saveConfigs();
		Lucent.config.saveGlobalConfig();

		categoryScrollMap.put(getNavKey(), scrollOffset);
		forwardHistory.push(new NavState(currentSidebarPage, currentModSettings, currentCategory, scrollOffset));
		NavState prev = history.pop();
		currentSidebarPage = prev.page;
		currentModSettings = prev.mod;
		currentCategory = prev.category;
		scrollOffset = prev.scrollOffset;
		categoryScrollMap.put(getNavKey(), scrollOffset);

		if (currentSidebarPage.equals("Mods")) moduleManager.loadConfigs();
		if (currentSidebarPage.equals("Preferences")) Lucent.config.loadGlobalConfig();

		recalculateLayout();
		refreshUI(true);
	}

	private void goForward() {
		if (forwardHistory.isEmpty()) return;

		if (currentSidebarPage.equals("Mods")) moduleManager.saveConfigs();
		Lucent.config.saveGlobalConfig();

		categoryScrollMap.put(getNavKey(), scrollOffset);
		history.push(new NavState(currentSidebarPage, currentModSettings, currentCategory, scrollOffset));
		NavState next = forwardHistory.pop();
		currentSidebarPage = next.page;
		currentModSettings = next.mod;
		currentCategory = next.category;
		scrollOffset = next.scrollOffset;
		categoryScrollMap.put(getNavKey(), scrollOffset);

		if (currentSidebarPage.equals("Mods")) moduleManager.loadConfigs();
		if (currentSidebarPage.equals("Preferences")) Lucent.config.loadGlobalConfig();

		recalculateLayout();
		refreshUI(true);
	}

	private void buildThemesWidgets() {
		scissorY = contentY + 20; 
		scissorH = contentH - 20;

		int cols  = 2; 
		int gap   = 20;
		int cardW = (contentW - PAD * 2 - gap * (cols - 1)) / cols;
		int cardH = 120;
		int sx    = contentX + PAD;
		int sy    = scissorY;
		int maxRow = 0;

		List<LucentTheme> themes = ThemeManager.AVAILABLE_THEMES;
		for (int i = 0; i < themes.size(); i++) {
			int col = i % cols;
			int row = i / cols;
			maxRow  = Math.max(maxRow, row);

			widgets.add(new ThemeCardWidget(
					sx + col * (cardW + gap),
					sy + row * (cardH + gap),
					cardW, cardH, themes.get(i)
			));
		}
		maxScroll = Math.max(0, (maxRow + 1) * (cardH + gap) + 40 - scissorH);
	}

	private void buildProfilesWidgets() {
		int sx = contentX + PAD;
		int sy = contentY + 20;
		int fullW = contentW - PAD * 2;

		// 1. Create Profile Header (Long input bar + Create button)
		overlayWidgets.add(new ProfileHeaderWidget(sx, sy, fullW));

		// 2. Profile Grid below
		int gridY = sy + 64;
		scissorY = gridY;
		scissorH = contentY + contentH - gridY - 20;

		int cols = 3; 
		int gap = 16;
		int cardW = (fullW - gap * (cols - 1)) / cols;
		int cardH = 130; 
		int maxRow = 0;

		List<String> profiles = moduleManager.getProfiles();
		String current = moduleManager.getCurrentProfile();

		for (int i = 0; i < profiles.size(); i++) {
			int col = i % cols;
			int row = i / cols;
			maxRow = Math.max(maxRow, row);
			widgets.add(new ProfileCardWidget(sx + col * (cardW + gap), gridY + row * (cardH + gap), cardW, cardH, profiles.get(i), profiles.get(i).equals(current)));
		}

		maxScroll = Math.max(0, (maxRow + 1) * (cardH + gap) + 40 - scissorH);
	}

	private void buildPreferencesWidgets() {
		scissorY = contentY + 20;
		scissorH = contentH - 20;
		int sx = contentX + PAD;
		int sy = scissorY;
		int itemW = contentW - PAD * 2;

		int currentY = sy;

		// 1. Open Animation
		widgets.add(new SettingRowWidget(sx, currentY, itemW, 74, L10n.translate("lucent.preferences.open_animation"), L10n.translate("lucent.preferences.open_animation.desc")));
		ToggleButton animBtn = new ToggleButton(sx + itemW - PAD - 48, currentY + 25, 48, 24, LucentConfig.openAnimation);
		animBtn.setOnChange(v -> { LucentConfig.openAnimation = v; Lucent.config.saveGlobalConfig(); });
		widgets.add(animBtn);
		currentY += 84;

		// 2. UI Blur
		widgets.add(new SettingRowWidget(sx, currentY, itemW, 74, L10n.translate("lucent.preferences.ui_blur"), L10n.translate("lucent.preferences.ui_blur.desc")));
		ToggleButton blurBtn = new ToggleButton(sx + itemW - PAD - 48, currentY + 25, 48, 24, LucentConfig.uiBlur);
		blurBtn.setOnChange(v -> { LucentConfig.uiBlur = v; Lucent.config.saveGlobalConfig(); });
		widgets.add(blurBtn);
		currentY += 84;

		// 3. UI Blur Strength
		widgets.add(new SettingRowWidget(sx, currentY, itemW, 74, L10n.translate("lucent.preferences.ui_blur_strength"), L10n.translate("lucent.preferences.ui_blur_strength.desc")));
		Slider blurSlider = new Slider(sx + itemW - PAD - 320, currentY + 25, 320, 24, 0, 20, 1, LucentConfig.uiBlurStrength);
		blurSlider.setOnChange(v -> LucentConfig.uiBlurStrength = (float)(double)v);
		blurSlider.setOnRelease(v -> Lucent.config.saveGlobalConfig());
		widgets.add(blurSlider);
		currentY += 84;

		// 4. Setup Language
		widgets.add(new SettingRowWidget(sx, currentY, itemW, 74, L10n.translate("lucent.preferences.language"), L10n.translate("lucent.preferences.language.desc")));
		Selector langSel = new Selector(sx + itemW - PAD - 148, currentY + 17, 148, 38, List.of("English", "Korean", "Chinese", "Japanese", "Russian", "Spanish", "Hebrew"));
		langSel.setValue(LucentConfig.setupLanguage);
		langSel.setOnChange(v -> { 
			LucentConfig.setupLanguage = v; 
			Lucent.config.saveGlobalConfig(); 
			L10n.load();
			refreshUI(true);
		});
		overlayWidgets.add(langSel);
		currentY += 84;

		// 5. UI Scale
		widgets.add(new SettingRowWidget(sx, currentY, itemW, 74, L10n.translate("lucent.preferences.ui_scale"), L10n.translate("lucent.preferences.ui_scale.desc")));
		Slider scaleSlider = new Slider(sx + itemW - PAD - 320, currentY + 25, 320, 24, 1.0, 2.0, 0.1, (double) LucentConfig.uiScale);
		scaleSlider.setOnRelease(v -> { 
			LucentConfig.uiScale = (float)(double)v; 
			Lucent.config.saveGlobalConfig();
			init(); // Re-calculate dimensions immediately
		});
		widgets.add(scaleSlider);
		currentY += 84;

		// 6. Render Premium Hats
		widgets.add(new SettingRowWidget(sx, currentY, itemW, 74, L10n.translate("lucent.preferences.render_hats"), L10n.translate("lucent.preferences.render_hats.desc")));
		ToggleButton renderHatsBtn = new ToggleButton(sx + itemW - PAD - 48, currentY + 25, 48, 24, LucentConfig.renderPremiumHats);
		renderHatsBtn.setOnChange(v -> { LucentConfig.renderPremiumHats = v; Lucent.config.saveGlobalConfig(); });
		widgets.add(renderHatsBtn);
		currentY += 84;

		// 7. Render Premium Wings
		widgets.add(new SettingRowWidget(sx, currentY, itemW, 74, L10n.translate("lucent.preferences.render_wings"), L10n.translate("lucent.preferences.render_wings.desc")));
		ToggleButton renderWingsBtn = new ToggleButton(sx + itemW - PAD - 48, currentY + 25, 48, 24, LucentConfig.renderPremiumWings);
		renderWingsBtn.setOnChange(v -> { LucentConfig.renderPremiumWings = v; Lucent.config.saveGlobalConfig(); });
		widgets.add(renderWingsBtn);
		currentY += 84;

		// 8. Render Premium Capes
		widgets.add(new SettingRowWidget(sx, currentY, itemW, 74, L10n.translate("lucent.preferences.render_capes"), L10n.translate("lucent.preferences.render_capes.desc")));
		ToggleButton renderCapesBtn = new ToggleButton(sx + itemW - PAD - 48, currentY + 25, 48, 24, LucentConfig.renderPremiumCapes);
		renderCapesBtn.setOnChange(v -> { LucentConfig.renderPremiumCapes = v; Lucent.config.saveGlobalConfig(); });
		widgets.add(renderCapesBtn);
		currentY += 84;

		// 9. Play Notification Sound
		widgets.add(new SettingRowWidget(sx, currentY, itemW, 74, L10n.translate("lucent.preferences.play_notification_sound"), L10n.translate("lucent.preferences.play_notification_sound.desc")));
		ToggleButton soundBtn = new ToggleButton(sx + itemW - PAD - 48, currentY + 25, 48, 24, LucentConfig.playNotificationSound);
		soundBtn.setOnChange(v -> { LucentConfig.playNotificationSound = v; Lucent.config.saveGlobalConfig(); });
		widgets.add(soundBtn);
		currentY += 84;

		// 10. Reset HUD Positions
		widgets.add(new SettingRowWidget(sx, currentY, itemW, 74, L10n.translate("lucent.preferences.reset_huds"), L10n.translate("lucent.preferences.reset_huds.desc")));
		int resetBtnW = 120;
		ActionButton resetHudBtn = new ActionButton(sx + itemW - PAD - resetBtnW, currentY + 19, resetBtnW, 36, L10n.translate("lucent.preferences.reset"));
		resetHudBtn.setOnClick(() -> {
			LucentAPI.getHUDManager().resetAll();
			UChat.chat("§aHUD positions have been reset!");
			ClientHandler.playSound(SoundEvents.PLAYER_LEVELUP, 2.0f, 0.85f);
		});
		widgets.add(resetHudBtn);
		currentY += 84;

		// 11. Version Info
		widgets.add(new SettingRowWidget(sx, currentY, itemW, 74, L10n.translate("lucent.preferences.version"), "Current: " + Lucent.VERSION + "  |  Latest: " + Lucent.LATEST_VERSION));

		int btnW = 120;
		ActionButton updateBtn = new ActionButton(sx + itemW - PAD - btnW, currentY + 19, btnW, 36, L10n.translate("lucent.preferences.update"));
		updateBtn.setOnClick(() -> {
			UDesktop.openBrowse(LucentConfig.GITHUB_LINK + "/releases");
		});
		widgets.add(updateBtn);

		// Action Buttons (Icon Buttons Grid)
		int iconBtnSize = 42;
		int gap = 16;

		// Row 1: load config, open config folder, info, license
		int row1W = 4 * iconBtnSize + 3 * gap;
		int row1X = sx + (itemW - row1W) / 2;
		int row1Y = currentY + 74 + 20;

		IconButtonWidget loadConfigBtn = new IconButtonWidget(row1X, row1Y, iconBtnSize, ICON_REFRESH, () -> {
			moduleManager.loadConfigs();
			Lucent.config.loadGlobalConfig();
			refreshUI(true);
			UChat.chat("§aConfig data has been reloaded!");
			ClientHandler.playSound(SoundEvents.PLAYER_LEVELUP, 2.0f, 0.85f);
		});
		widgets.add(loadConfigBtn);

		IconButtonWidget openConfigBtn = new IconButtonWidget(row1X + (iconBtnSize + gap), row1Y, iconBtnSize, ICON_FOLDER, () -> {
			UDesktop.openPath(OSUtils.getLucentDir().toPath());
		});
		widgets.add(openConfigBtn);

		IconButtonWidget infoBtn = new IconButtonWidget(row1X + (iconBtnSize + gap) * 2, row1Y, iconBtnSize, ICON_INFO, () -> {
			UDesktop.openBrowse("https://silencedev.kro.kr/en/products/lucent");
		});
		widgets.add(infoBtn);

		IconButtonWidget licenseBtn = new IconButtonWidget(row1X + (iconBtnSize + gap) * 3, row1Y, iconBtnSize, ICON_COPYRIGHT, () -> {
			UDesktop.openBrowse(LucentConfig.LICENSE_LINK);
		});
		widgets.add(licenseBtn);

		// Row 2: discord, github
		int row2W = 2 * iconBtnSize + gap;
		int row2X = sx + (itemW - row2W) / 2;
		int row2Y = row1Y + iconBtnSize + 14;

		IconButtonWidget discordBtn = new IconButtonWidget(row2X, row2Y, iconBtnSize, LucentResourceManager.iconDiscord, () -> {
			UDesktop.openBrowse(LucentConfig.DISCORD_LINK);
		});
		widgets.add(discordBtn);

		IconButtonWidget githubBtn = new IconButtonWidget(row2X + iconBtnSize + gap, row2Y, iconBtnSize, ICON_CODE, () -> {
			UDesktop.openBrowse(LucentConfig.GITHUB_LINK);
		});
		widgets.add(githubBtn);

		maxScroll = Math.max(0, row2Y + iconBtnSize + 30 - scissorY - scissorH);
	}

	private void buildPlaceholderWidgets(String pageName) {
		scissorY = contentY;
		scissorH = contentH;
		maxScroll = 0;
		// Placeholder UI will be rendered in empty state
	}

	private void buildMainWidgets() {
		scissorY = contentY + 54;
		scissorH = contentH - 54;

		List<Mod> mods = getFilteredMods();

		int cols  = 4;
		int gap   = 16;
		int cardW = (contentW - PAD * 2 - gap * (cols - 1)) / cols;
		int cardH = 120;
		int sx    = contentX + PAD;
		int sy    = scissorY + 10;
		int maxRow = 0;

		for (int i = 0; i < mods.size(); i++) {
			int col = i % cols;
			int row = i / cols;
			maxRow  = Math.max(maxRow, row);
			widgets.add(new ModCardWidget(
				sx + col * (cardW + gap),
				sy + row * (cardH + gap),
				cardW, cardH, mods.get(i)
			));
		}
		maxScroll = Math.max(0, (maxRow + 1) * (cardH + gap) + 20 - scissorH);
	}

	private List<Mod> getFilteredMods() {
		String q = (searchField == null) ? "" : searchField.getValue().trim().toLowerCase();
		List<Mod> out = new ArrayList<>();
		for (Mod m : moduleManager.modules) {
			boolean catOk = currentCategory.equals("All") || m.category.equals(currentCategory);
			boolean qOk = q.isEmpty()
				|| L10n.translate(m.name).toLowerCase().contains(q)
				|| (m.searchTags != null && m.searchTags.toLowerCase().contains(q));
			if (catOk && qOk) out.add(m);
		}
		out.sort((m1, m2) -> Boolean.compare(m2.isFavorite, m1.isFavorite));
		return out;
	}

	private void buildSettingsWidgets() {
		scissorY = contentY;
		scissorH = contentH;

		int sx    = contentX + PAD;
		int curY  = scissorY + 66;
		int itemW = contentW - PAD * 2;

		Map<String, List<Object>> configGroups = groupConfigMembers();
		Map<String, List<Field>> extraGroups = groupExtraMembers();

		List<String> allCategories = new ArrayList<>();
		for (String cat : configGroups.keySet()) if (!allCategories.contains(cat)) allCategories.add(cat);
		for (String cat : extraGroups.keySet()) if (!allCategories.contains(cat)) allCategories.add(cat);

		allCategories.sort((cat1, cat2) -> {
			boolean isGen1 = LucentCategory.GENERAL.equals(cat1) || "General".equals(cat1);
			boolean isGen2 = LucentCategory.GENERAL.equals(cat2) || "General".equals(cat2);
			if (isGen1 && !isGen2) return -1;
			if (!isGen1 && isGen2) return 1;

			int p1 = getMergedCategoryPriority(cat1, configGroups.get(cat1), extraGroups.get(cat1));
			int p2 = getMergedCategoryPriority(cat2, configGroups.get(cat2), extraGroups.get(cat2));
			if (p1 != p2) return Integer.compare(p2, p1);
			return cat1.compareToIgnoreCase(cat2);
		});

		for (String category : allCategories) {
			List<Object> configMembers = configGroups.get(category);
			List<Field> extraMembers = extraGroups.get(category);

			boolean hasConfig = configMembers != null && !configMembers.isEmpty();
			boolean hasExtra = extraMembers != null && !extraMembers.isEmpty();

			if (hasConfig || hasExtra) {
				widgets.add(new CategoryLabelWidget(sx, curY, itemW, category));
				curY += 40;
			}

			if (hasConfig) {
				for (Object member : configMembers) {
					curY += buildConfigRowAndReturnHeight(member, sx, curY, itemW);
				}
				curY += 16;
			}

			if (hasExtra) {
				curY += buildExtraBlockForCategory(sx, curY, itemW, extraMembers);
			}
		}

		maxScroll = Math.max(0, curY - scissorY + 10 - scissorH);
	}

	private int buildConfigRowAndReturnHeight(Object member, int sx, int curY, int itemW) {
		ModConfig cfg = (member instanceof Field f) ? f.getAnnotation(ModConfig.class) : ((Method)member).getAnnotation(ModConfig.class);
		String cfgName = cfg.name();
		String cfgDesc = cfg.description();

		// 기본 높이를 74로 복구, 설명이 1줄을 넘을 때만 추가
		int descLines = countDescLines(L10n.translate(cfgDesc), (float)(itemW - 32 - 110), 14f);
		int rowH = 74 + Math.max(0, descLines - 1) * 17;
		widgets.add(new SettingRowWidget(sx, curY, itemW, rowH, L10n.translate(cfgName), L10n.translate(cfgDesc)));

		try {
			Object val = null;
			if (member instanceof Field f) {
				f.setAccessible(true);
				val = f.get(currentModSettings);
			}

			int ux = sx + itemW - PAD; // 컨트롤들의 Y축 베이스 (박스 상단에서 약 25px 아래가 첫 줄 중앙)
			int controlYBase = curY + 25; 

			switch (cfg.type()) {
				case SWITCH -> {
					ToggleButton toggleButton = new ToggleButton(ux - 48, controlYBase, 48, 24, (boolean) val);
					final Field field = (member instanceof Field f) ? f : null;
					if (field != null) {
						String fid = field.getName();
						toggleButton.setId(fid);
						if (toggleAnimCache.containsKey(fid)) {
							toggleButton.setAnimProgress(toggleAnimCache.get(fid));
						}
					}
					final Object finalVal = val;
					toggleButton.setOnChange(v -> {
						try {
							boolean old = (boolean) finalVal;
							if (field != null) field.set(currentModSettings, v);
							ConfigEvent.TOGGLE_BUTTON.invoker().onChange(new ConfigEvent.ToggleButtonEvent(currentModSettings, field, field != null ? field.getName() : "", old, v));
							refreshUI(true); // Preserve scroll position and animation state
						} catch (Exception e) {}
					});
					widgets.add(toggleButton);
				}
				case SLIDER -> {
					double dVal = (val instanceof Number n) ? n.doubleValue() : 0.0;
					final Field field = (member instanceof Field f) ? f : null;
					Slider.SliderType sType = Slider.SliderType.DOUBLE;

					if (field != null) {
						Class<?> fType = field.getType();
						if (fType == float.class || fType == Float.class) sType = Slider.SliderType.FLOAT;
						else if (fType == int.class || fType == Integer.class) sType = Slider.SliderType.INT;
					}

					Slider slider = new Slider(ux - 320, controlYBase, 320, 24, cfg.min(), cfg.max(), cfg.step(), dVal, sType);
					slider.setOnChange(v -> {
						try {
							double old = dVal;
							if (field != null) {
								Class<?> fType = field.getType();
								if (fType == float.class || fType == Float.class) field.set(currentModSettings, v.floatValue());
								else if (fType == int.class || fType == Integer.class) field.set(currentModSettings, (int) Math.round(v));
								else field.set(currentModSettings, v);
							}
							ConfigEvent.SLIDER.invoker().onChange(new ConfigEvent.SliderEvent(currentModSettings, field, field != null ? field.getName() : "", old, v));
						} catch (Exception e) {}
					});
					widgets.add(slider);
				}
				case SELECTOR -> {
					List<String> rawOpts = List.of(cfg.options());
					List<String> displayOpts = new ArrayList<>();
					String moduleid = currentModSettings.getClass().getSimpleName().toLowerCase();
					final Field field = (member instanceof Field f) ? f : null;
					String fieldid = (field != null) ? field.getName().toLowerCase() : "";
					for (String opt : rawOpts) {
						String key = "lucent.config.lucentclient." + moduleid + ".property." + fieldid + "." + opt.toLowerCase().replace(" ", "_");
						String translated = L10n.translate(key);
						if (translated.equals(key)) {
							displayOpts.add(opt);
						} else {
							displayOpts.add(translated);
						}
					}
					Selector selector = new Selector(ux - 160, controlYBase - 8, 160, 38, rawOpts, displayOpts);
					selector.setValue((String) val);
					final Object finalVal = val;
					selector.setOnChange(v -> {
						try {
							String old = (String) finalVal;
							if (field != null) field.set(currentModSettings, v);
							ConfigEvent.SELECTOR.invoker().onChange(new ConfigEvent.SelectorEvent(currentModSettings, field, field != null ? field.getName() : "", old, v));
							refreshUI(true);
						} catch (Exception e) {}
					});
					overlayWidgets.add(selector);
				}
				case COLOR -> {
					int initialColor = 0xFFFFFFFF;
					if (val instanceof Color cObj) initialColor = cObj.getRGB();
					else if (val instanceof Number nObj) initialColor = nObj.intValue();

					int width = 64;
					ColorPickerButton cp = new ColorPickerButton(ux - width, controlYBase - 8, width, 38, initialColor);
					final Field f = (member instanceof Field field) ? field : null;
					final int finalColor = initialColor;
					cp.setOnChange(c -> { 
						try { 
							int old = finalColor;
							if (f != null) {
								if (f.getType() == Color.class) f.set(currentModSettings, new Color(c, true));
								else f.set(currentModSettings, c);
							}
							ConfigEvent.COLOR_PICKER.invoker().onChange(new ConfigEvent.ColorPickerEvent(currentModSettings, f, f != null ? f.getName() : "", old, c));
						} catch (Exception e) {} 
					});
					overlayWidgets.add(cp);
				}
				case BUTTON -> {
					String btnText = cfg.display();
					int btnW = (btnText == null || btnText.isEmpty()) ? 44 : 100;
					ActionButton actionButton = new ActionButton(ux - btnW, controlYBase - 6, btnW, 34, btnText);
					if (member instanceof Method m) {
						actionButton.setOnClick(() -> {
							try {
								m.setAccessible(true);
								m.invoke(currentModSettings);
							} catch (Exception e) {}
						});
					} else if (member instanceof @SuppressWarnings("unused") Field f && val instanceof Runnable r) {
						actionButton.setOnClick(r);
					}
					widgets.add(actionButton);
				}
				case KEYBIND -> {
					KeyBind initialBind = null;
					if (val instanceof KeyBind kb) initialBind = kb;
					KeyBindButton kbb = new KeyBindButton(ux - 128, controlYBase - 8, 128, 38, initialBind, cfg.keymode());
					final Field field = (member instanceof Field f) ? f : null;
					final KeyBind finalBind = initialBind;
					kbb.setOnChange(v -> {
						try {
							KeyBind old = finalBind;
							if (field != null) field.set(currentModSettings, v);
							ConfigEvent.KEY_BIND.invoker().onChange(new ConfigEvent.KeyBindEvent(currentModSettings, field, field != null ? field.getName() : "", old, v));
						} catch (Exception e) {}
					});
					widgets.add(kbb);
				}
				case TEXT -> {
					TextBox tb = new TextBox(ux - 200, controlYBase - 6, 200, 34, (String) val);
					final Field field = (member instanceof Field f) ? f : null;
					final Object finalVal = val;
					tb.setOnChange(v -> {
						try {
							String old = (String) finalVal;
							if (field != null) field.set(currentModSettings, v);
							ConfigEvent.TEXT_BOX.invoker().onChange(new ConfigEvent.TextBoxEvent(currentModSettings, field, field != null ? field.getName() : "", old, v));
						} catch (Exception e) {}
					});
					widgets.add(tb);
				}
			}
		} catch (Exception e) {}

		return rowH + 10;
	}

	/** Group Extra fields by category */
	private Map<String, List<Field>> groupExtraMembers() {
		String query = (searchField == null) ? "" : searchField.getValue().trim().toLowerCase();
		Class<?> clazz = currentModSettings.getClass();
		List<Field> allFields = new ArrayList<>();
		for (Field f : clazz.getDeclaredFields()) {
			if (f.isAnnotationPresent(ModConfigExtra.class)) {
				f.setAccessible(true);
				allFields.add(f);
			}
		}
		allFields.sort((a, b) -> {
			ModConfigExtra ca = a.getAnnotation(ModConfigExtra.class);
			ModConfigExtra cb = b.getAnnotation(ModConfigExtra.class);
			if (ca.priority() != cb.priority()) return Integer.compare(cb.priority(), ca.priority());
			return ca.name().compareToIgnoreCase(cb.name());
		});

		Map<String, List<Field>> map = new LinkedHashMap<>();
		for (Field f : allFields) {
			ModConfigExtra cfg = f.getAnnotation(ModConfigExtra.class);
			if (cfg.hidden()) continue;
			if (!query.isEmpty()) {
				boolean match = L10n.translate(cfg.name()).toLowerCase().contains(query)
						|| L10n.translate(cfg.description()).toLowerCase().contains(query)
						|| L10n.translate(cfg.category()).toLowerCase().contains(query);
				if (!match) continue;
			}
			if (!cfg.parent().isEmpty() && !isParentActive(cfg.parent(), cfg.selector())) continue;
			map.computeIfAbsent(L10n.translate(cfg.category()), k -> new ArrayList<>()).add(f);
		}

		return map;
	}



	private int buildExtraBlockForCategory(int sx, int curY, int itemW, List<Field> fields) {
		int blockPadH = 12;
		int colGap = 10; // 열 사이 간격
		int colW = (itemW - blockPadH * 2 - colGap) / 2; // 2열, 좌우 패딩 고려
		int cellH = 44;
		int cellPad = 8;

		int totalRows = countExtraRows(fields);
		int blockH = blockPadH * 2 + totalRows * cellH + Math.max(0, totalRows - 1) * 4;

		final int bx = sx, by = curY, bw = itemW, bh = blockH;
		widgets.add(new UIWidget(bx, by, bw, bh) {
			@Override
			protected void renderWidget(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
				SkijaRenderer.rect(bx, by, bw, bh, UIColors.CARD_BG, 10f);
				SkijaRenderer.outlineRect(bx, by, bw, bh, 1f, UIColors.ITEM_BORDER, 10f);
			}
		});

		int rowIdx = 0;
		int colIdx = 0;
		for (Field field : fields) {
			ModConfigExtra cfg = field.getAnnotation(ModConfigExtra.class);
			if (cfg.forceline() && colIdx != 0) {
				rowIdx++;
				colIdx = 0;
			}
			int cellX = sx + blockPadH + colIdx * (colW + colGap);
			int cellY = curY + blockPadH + rowIdx * (cellH + 4);
			buildExtraCell(field, cfg, cellX, cellY, colW, cellH, cellPad);
			colIdx++;
			if (colIdx >= 2) {
				colIdx = 0;
				rowIdx++;
			}
		}
		return blockH + 16;
	}

	/** Calculate total row count (with forceline) */
	private int countExtraRows(List<Field> fields) {
		int rows = 0, col = 0;
		for (Field f : fields) {
			ModConfigExtra cfg = f.getAnnotation(ModConfigExtra.class);
			if (cfg.forceline() && col != 0) { rows++; col = 0; }
			col++;
			if (col >= 2) { col = 0; rows++; }
		}
		if (col > 0) rows++;
		return Math.max(1, rows);
	}

	/**
	 * Extra 셀 하나 빌드.
	 * forcewidget=false(기본): [타이틀 | 위젯] — 타이틀 왼쪽, 위젯 오른쪽
	 *   align=LEFT  → 위젯이 타이틀 바로 오른쪽에 붙음(왼쪽 정렬)
	 *   align=RIGHT → 위젯이 오른쪽 끝에 붙음
	 * forcewidget=true: [위젯 | 타이틀] — 위젯 왼쪽, 타이틀 오른쪽
	 *   align=LEFT  → 타이틀이 위젯 바로 오른쪽에 붙음
	 *   align=RIGHT → 타이틀이 오른쪽 끝에 붙음
	 */
	private void buildExtraCell(Field field, ModConfigExtra cfg, int cx, int cy, int colW, int cellH, int pad) {
		try {
			field.setAccessible(true);
			Object val = field.get(currentModSettings);

			String label = L10n.translate(cfg.name());
			String desc  = cfg.description();
			int textColor = UIColors.TEXT_PRIMARY;
			float fontSize = 13f;
			boolean widgetFirst = cfg.forcewidget();
			Align align = cfg.align();

			// 설명 있으면 호버 툴팁 위젯
			if (desc != null && !desc.isEmpty()) {
				widgets.add(new ExtraTooltipWidget(cx, cy, colW, cellH, L10n.translate(desc)));
			}

			int widgetW, widgetH;
			switch (cfg.type()) {
				case SWITCH  -> { widgetW = 40; widgetH = 20; }
				case SLIDER  -> { widgetW = Math.min(260, colW - pad * 2 - 40); widgetH = 18; }
				case SELECTOR-> { widgetW = Math.min(128, colW - pad * 2 - 20); widgetH = 32; }
				case COLOR   -> { widgetW = 52;  widgetH = 28; }
				case BUTTON  -> { String bt = cfg.display(); widgetW = (bt == null || bt.isEmpty()) ? 36 : Math.min(80, colW - pad * 2 - 20); widgetH = 26; }
				case KEYBIND -> { widgetW = Math.min(112, colW - pad * 2 - 20); widgetH = 32; }
				case TEXT    -> { widgetW = Math.min(148, colW - pad * 2 - 20); widgetH = 28; }
				default      -> { widgetW = 60;  widgetH = 24; }
			}

			int widgetX, labelX;
			float labelW;
			int widgetPadding = 12;

			// forcewidget : true
			if (widgetFirst) {
				widgetX = cx + pad;
				int rightAreaStart = widgetX + widgetW + widgetPadding;
				int rightAreaEnd   = cx + colW - pad;
				labelW = rightAreaEnd - rightAreaStart;

				if (align == Align.LEFT) labelX = rightAreaStart;
				else labelX = (int)(rightAreaEnd - SkijaRenderer.textWidth(label, Fonts.PRETENDARD_MEDIUM, fontSize));

			}

			// forcewidget : false
			else {
				if (align == Align.RIGHT) widgetX = cx + colW - pad - widgetW;
				else {
					widgetX = (int)(cx + pad + SkijaRenderer.textWidth(label, Fonts.PRETENDARD_MEDIUM, fontSize) + widgetPadding);
					widgetX = Math.min(widgetX, cx + colW - pad - widgetW); // protect overflow
				}
				labelX = cx + pad;
				labelW = widgetX - cx - pad - 4;
			}

			int widgetY = cy + (cellH - widgetH) / 2;

			switch (cfg.type()) {
				case SWITCH -> {
					ToggleButton tb = new ToggleButton(widgetX, widgetY, widgetW, widgetH, (boolean) val);
					String fid = field.getName();
					tb.setId(fid);
					if (toggleAnimCache.containsKey(fid)) tb.setAnimProgress(toggleAnimCache.get(fid));
					final Object finalVal = val;
					tb.setOnChange(v -> {
						try {
							boolean old = (boolean) finalVal;
							field.set(currentModSettings, v);
							ConfigEvent.TOGGLE_BUTTON.invoker().onChange(new ConfigEvent.ToggleButtonEvent(currentModSettings, field, field.getName(), old, v));
							refreshUI(true);
						} catch (Exception e) {}
					});
					widgets.add(tb);
				}
				case SLIDER -> {
					double dVal = (val instanceof Number n) ? n.doubleValue() : 0.0;
					Slider.SliderType sType = Slider.SliderType.DOUBLE;
					Class<?> fType = field.getType();
					if (fType == float.class || fType == Float.class) sType = Slider.SliderType.FLOAT;
					else if (fType == int.class || fType == Integer.class) sType = Slider.SliderType.INT;
					Slider slider = new Slider(widgetX, widgetY, widgetW, widgetH, cfg.min(), cfg.max(), cfg.step(), dVal, sType);
					slider.setOnChange(v -> {
						try {
							double old = dVal;
							Class<?> ft = field.getType();
							if (ft == float.class || ft == Float.class) field.set(currentModSettings, v.floatValue());
							else if (ft == int.class || ft == Integer.class) field.set(currentModSettings, (int) Math.round(v));
							else field.set(currentModSettings, v);
							ConfigEvent.SLIDER.invoker().onChange(new ConfigEvent.SliderEvent(currentModSettings, field, field.getName(), old, v));
						} catch (Exception e) {}
					});
					widgets.add(slider);
				}
				case SELECTOR -> {
					List<String> rawOpts = List.of(cfg.options());
					List<String> displayOpts = new ArrayList<>();
					String moduleid = currentModSettings.getClass().getSimpleName().toLowerCase();
					String fieldid = field.getName().toLowerCase();
					for (String opt : rawOpts) {
						String key = "lucent.config.lucentclient." + moduleid + ".property." + fieldid + "." + opt.toLowerCase().replace(" ", "_");
						String translated = L10n.translate(key);
						if (translated.equals(key)) {
							displayOpts.add(opt);
						} else {
							displayOpts.add(translated);
						}
					}
					Selector sel = new Selector(widgetX, widgetY, widgetW, widgetH, rawOpts, displayOpts);
					sel.setValue((String) val);
					final Object finalVal = val;
					sel.setOnChange(v -> {
						try {
							String old = (String) finalVal;
							field.set(currentModSettings, v);
							ConfigEvent.SELECTOR.invoker().onChange(new ConfigEvent.SelectorEvent(currentModSettings, field, field.getName(), old, v));
							refreshUI(true);
						} catch (Exception e) {}
					});
					overlayWidgets.add(sel);
				}
				case COLOR -> {
					int initialColor = 0xFFFFFFFF;
					if (val instanceof Color cObj) initialColor = cObj.getRGB();
					else if (val instanceof Number nObj) initialColor = nObj.intValue();
					ColorPickerButton cp = new ColorPickerButton(widgetX, widgetY, widgetW, widgetH, initialColor);
					final int finalColor = initialColor;
					cp.setOnChange(c -> {
						try {
							int old = finalColor;
							if (field.getType() == Color.class) field.set(currentModSettings, new Color(c, true));
							else field.set(currentModSettings, c);
							ConfigEvent.COLOR_PICKER.invoker().onChange(new ConfigEvent.ColorPickerEvent(currentModSettings, field, field.getName(), old, c));
						} catch (Exception e) {}
					});
					overlayWidgets.add(cp);
				}
				case BUTTON -> {
					String btnText = cfg.display();
					ActionButton ab = new ActionButton(widgetX, widgetY, widgetW, widgetH, btnText);
					if (field.getType() == Runnable.class && val instanceof Runnable r) ab.setOnClick(r);
					widgets.add(ab);
				}
				case KEYBIND -> {
					KeyBind initialBind = (val instanceof KeyBind kb) ? kb : null;
					KeyBindButton kbb = new KeyBindButton(widgetX, widgetY, widgetW, widgetH, initialBind, cfg.keymode());
					final KeyBind finalBind = initialBind;
					kbb.setOnChange(v -> {
						try {
							KeyBind old = finalBind;
							field.set(currentModSettings, v);
							ConfigEvent.KEY_BIND.invoker().onChange(new ConfigEvent.KeyBindEvent(currentModSettings, field, field.getName(), old, v));
						} catch (Exception e) {}
					});
					widgets.add(kbb);
				}
				case TEXT -> {
					TextBox tb2 = new TextBox(widgetX, widgetY, widgetW, widgetH, (String) val);
					final Object finalVal = val;
					tb2.setOnChange(v -> {
						try {
							String old = (String) finalVal;
							field.set(currentModSettings, v);
							ConfigEvent.TEXT_BOX.invoker().onChange(new ConfigEvent.TextBoxEvent(currentModSettings, field, field.getName(), old, v));
						} catch (Exception e) {}
					});
					widgets.add(tb2);
				}
			}

			if (labelW > 0) renderExtraLabel(label, labelX, cy, labelW, cellH, fontSize, textColor);

		} catch (Exception ignored) {}
	}

	private void renderExtraLabel(String label, float lx, int cy, float maxW, int cellH, float fontSize, int color) {
		final float fx = lx, fy = cy + (cellH - fontSize) / 2f, fw = maxW;
		final String text = label;
		final int fc = color;
		final float fs = fontSize;
		widgets.add(new UIWidget((int)fx, (int)fy, (int)fw, (int)fs + 2) {
			@Override
			protected void renderWidget(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
				SkijaRenderer.pushScissor(fx, fy - 2, fw, fs + 4);
				SkijaRenderer.text(text, fx, fy, Fonts.PRETENDARD_MEDIUM, fc, fs);
				SkijaRenderer.popScissor();
			}
		});
	}

	/** Hover Tooltip for ExtraConfig Widget */
	private class ExtraTooltipWidget extends UIWidget {

		private final String tooltip;
		private long hoverStartMs = -1L;
		private float tooltipAlpha = 0f;
		private int lastMx = Integer.MIN_VALUE, lastMy = Integer.MIN_VALUE;
		private static final long DELAY_MS = 2000L;
		private static final float FADE_MS = 500f;
		private static final int TIP_PAD = 8;

		public ExtraTooltipWidget(int x, int y, int w, int h, String tooltip) {
			super(x, y, w, h);
			this.tooltip = tooltip;
		}

		@Override
		protected void renderWidget(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
			boolean hovering = mx >= x && mx <= x + width && my >= y && my <= y + height;
			if (hovering) {
				// 마우스가 조금이라도 움직이면 리셋
				boolean moved = (mx != lastMx || my != lastMy);
				lastMx = mx; lastMy = my;
				if (moved) {
					hoverStartMs = System.currentTimeMillis();
					tooltipAlpha = 0f;
				}
				else if (hoverStartMs < 0) {
					hoverStartMs = System.currentTimeMillis();
				}
				long elapsed = System.currentTimeMillis() - hoverStartMs;
				if (elapsed >= DELAY_MS) {
					float fadeProgress = Math.min(1f, (elapsed - DELAY_MS) / FADE_MS);
					tooltipAlpha = UAnimation.Easing.easeOut(fadeProgress);
				}
				if (tooltipAlpha > 0f) {
					float fs = 12f;
					float tw = SkijaRenderer.textWidth(tooltip, Fonts.PRETENDARD_LIGHT, fs);
					float bw = tw + TIP_PAD * 2;
					float bh = fs + TIP_PAD * 2;
					float tx = x + (width - bw) / 2f;
					float ty = y - bh - 6;
					SkijaRenderer.rect(tx, ty, bw, bh, UIColors.withAlpha(0xF0202028, (int)(tooltipAlpha * 0xF0)), 6f);
					SkijaRenderer.outlineRect(tx, ty, bw, bh, 1f, UIColors.withAlpha(UIColors.ITEM_BORDER, (int)(tooltipAlpha * 255)), 6f);
					SkijaRenderer.text(tooltip, tx + TIP_PAD, ty + TIP_PAD, Fonts.PRETENDARD_LIGHT, UIColors.withAlpha(UIColors.TEXT_PRIMARY, (int)(tooltipAlpha * 255)), fs);
				}
			} else {
				hoverStartMs = -1L;
				tooltipAlpha = 0f;
				lastMx = Integer.MIN_VALUE;
				lastMy = Integer.MIN_VALUE;
			}
		}

	}

	/** 설명 텍스트가 maxWidth 안에서 몇 줄이 되는지 계산 */
	private int countDescLines(String text, float maxWidth, float fontSize) {
		if (text == null || text.isEmpty()) return 1;
		String stripped = LucentUtils.stripColorCodes(text);
		String[] parts = stripped.split("\\n", -1);
		int total = 0;
		for (String part : parts) {
			if (part.isEmpty()) { total++; continue; }
			float lineW = SkijaRenderer.textWidth(part, Fonts.PRETENDARD_LIGHT, fontSize);
			int linesForPart = (int) Math.ceil(Math.max(1.0, (double)lineW / maxWidth));
			total += linesForPart;
		}
		return Math.max(1, total);
	}

	private Map<String, List<Object>> groupConfigMembers() {
		String query = (searchField == null) ? "" : searchField.getValue().trim().toLowerCase();
		Class<?> clazz = currentModSettings.getClass();

		List<Object> allMembers = modMemberCache.computeIfAbsent(clazz, c -> {
			List<Object> members = new ArrayList<>();
			for (Field field : c.getDeclaredFields()) {
				if (field.isAnnotationPresent(ModConfig.class)) {
					field.setAccessible(true);
					members.add(field);
				}
			}
			for (Method method : c.getDeclaredMethods()) {
				if (method.isAnnotationPresent(ModConfig.class)) {
					method.setAccessible(true);
					members.add(method);
				}
			}
			// Sort by priority (higher first), then name
			members.sort((a, b) -> {
				ModConfig c1 = (a instanceof Field f) ? f.getAnnotation(ModConfig.class) : ((Method)a).getAnnotation(ModConfig.class);
				ModConfig c2 = (b instanceof Field f) ? f.getAnnotation(ModConfig.class) : ((Method)b).getAnnotation(ModConfig.class);
				if (c1.priority() != c2.priority()) return Integer.compare(c2.priority(), c1.priority());
				return c1.name().compareToIgnoreCase(c2.name());
			});
			return members;
		});

		Map<String, List<Object>> map = new LinkedHashMap<>();
		for (Object member : allMembers) {
			ModConfig cfg = (member instanceof Field f) ? f.getAnnotation(ModConfig.class) : ((Method)member).getAnnotation(ModConfig.class);

			if (cfg.hidden()) continue;

			// Handle Search
			if (!matchesSearch(cfg, query)) continue;

			// Handle Parent Dependency
			if (!cfg.parent().isEmpty()) {
				if (!isParentActive(cfg.parent(), cfg.selector())) continue;
			}

			map.computeIfAbsent(L10n.translate(cfg.category()), k -> new ArrayList<>()).add(member);
		}

		return map;
	}

	private int getMergedCategoryPriority(String category, List<Object> cMembers, List<Field> eMembers) {
		Class<?> clazz = currentModSettings.getClass();
		ModConfig.CategoryPriority[] annos = clazz.getAnnotationsByType(ModConfig.CategoryPriority.class);
		for (ModConfig.CategoryPriority cp : annos) {
			if (L10n.translate(cp.name()).equalsIgnoreCase(category)) return cp.priority();
		}

		int max = Integer.MIN_VALUE;
		if (cMembers != null) {
			for (Object m : cMembers) {
				ModConfig cfg = (m instanceof Field f) ? f.getAnnotation(ModConfig.class) : ((Method)m).getAnnotation(ModConfig.class);
				if (cfg.priority() > max) max = cfg.priority();
			}
		}
		if (eMembers != null) {
			for (Field f : eMembers) {
				int p = f.getAnnotation(ModConfigExtra.class).priority();
				if (p > max) max = p;
			}
		}
		return max == Integer.MIN_VALUE ? 0 : max;
	}

	private boolean isParentActive(String fieldName, String selectorValue) {
		try {
			boolean negate = fieldName.startsWith("!");
			String actualName = negate ? fieldName.substring(1) : fieldName;
			Field f = currentModSettings.getClass().getDeclaredField(actualName);
			f.setAccessible(true);
			Object val = f.get(currentModSettings);

			boolean active = false;
			if (selectorValue != null && !selectorValue.isEmpty()) {
				if (val != null) {
					String strVal = String.valueOf(val);
					active = negate ? !strVal.equals(selectorValue) : strVal.equals(selectorValue);
				}
			} else {
				if (val instanceof Boolean b) {
					active = negate ? !b : b;
				}
			}

			if (!active) return false;

			// Check if the parent field itself has a parent
			ModConfig cfg = f.getAnnotation(ModConfig.class);
			if (cfg != null && !cfg.parent().isEmpty()) {
				return isParentActive(cfg.parent(), cfg.selector());
			}
			ModConfigExtra extra = f.getAnnotation(ModConfigExtra.class);
			if (extra != null && !extra.parent().isEmpty()) {
				return isParentActive(extra.parent(), extra.selector());
			}
			return true;
		} catch (Exception e) {}
		return false;
	}

	private boolean matchesSearch(ModConfig cfg, String q) {
		if (q == null || q.isEmpty()) return true;
		return (   L10n.translate(cfg.name()).toLowerCase().contains(q)
				|| L10n.translate(cfg.description()).toLowerCase().contains(q)
				|| L10n.translate(cfg.category()).toLowerCase().contains(q)
		);
	}

	private void drawFrame() {
		int round = 14;
		SkijaRenderer.rect(winX + SIDEBAR_W, winY, WINDOW_W - SIDEBAR_W, WINDOW_H, UIColors.WIN_BG, 0,round,round,0);
		SkijaRenderer.rect(winX, winY, SIDEBAR_W, WINDOW_H, UIColors.SIDEBAR_BG, round,0,0,round);
	}

	private void renderHudPreviewPanel(GuiGraphicsExtractor graphics) {
		int round = 14;
		SkijaRenderer.rect(previewX, previewY, previewW, previewH, UIColors.WIN_BG, round);
		SkijaRenderer.text("HUD Preview", previewX + PAD, previewY + 25f, Fonts.PRETENDARD_SEMIBOLD, UIColors.TEXT_PRIMARY, 18f);
		SkijaRenderer.rect(previewX + PAD, previewY + TOPBAR_H, previewW - PAD * 2, 1f, UIColors.DIVIDER);

		List<LucentHUD> linked = LucentAPI.getHUDManager().getHUDsByModule(currentModSettings.getClass());
		if (linked.isEmpty()) return;

		float boxX = previewX + PAD;
		float boxY = previewY + TOPBAR_H + PAD;
		float boxW = previewW - PAD * 2;
		float boxH = previewH - TOPBAR_H - PAD * 2;
		float slotGap = 12f;
		int count = linked.size();
		float slotH = (boxH - slotGap * (count - 1)) / count;

		for (int i = 0; i < count; i++) {
			LucentHUD hud = linked.get(i);
			float slotY = boxY + i * (slotH + slotGap);

			SkijaRenderer.rect(boxX, slotY, boxW, slotH, UIColors.CARD_BG, 8f);
			SkijaRenderer.outlineRect(boxX, slotY, boxW, slotH, 1f, UIColors.ITEM_BORDER, 8f);

			if (hud.getRenderType() != RenderType.SKIJA) continue;

			float rx = hud.getRenderX();
			float ry = hud.getRenderY();
			float rw = hud.getScaledWidth();
			float rh = hud.getScaledHeight();
			float fitScale = (rw > 0 && rh > 0)
					? Math.min(1f, Math.min((boxW - 24f) / rw, (slotH - 24f) / rh))
					: 1f;
			float slotCx = boxX + boxW / 2f;
			float slotCy = slotY + slotH / 2f;

			SkijaRenderer.pushScissor(boxX + 4f, slotY + 4f, boxW - 8f, slotH - 8f);
			SkijaRenderer.push();
			SkijaRenderer.translate(slotCx, slotCy);
			SkijaRenderer.scale(fitScale, fitScale);
			SkijaRenderer.translate(-(rx + rw / 2f), -(ry + rh / 2f));
			hud.preview(graphics);
			SkijaRenderer.pop();
			SkijaRenderer.popScissor();
		}
	}

	private void renderMinecraftHudPreviews(GuiGraphicsExtractor graphics) {
		if (LucentConfig.openAnimation && openAnimationProgress < 0.99f) return;

		List<LucentHUD> linked = LucentAPI.getHUDManager().getHUDsByModule(currentModSettings.getClass());
		if (linked.isEmpty()) return;

		int screenW = UDisplay.getScreenWidth();
		if (screenW <= 0) return;

		float gs = SkijaRenderer.getStandardGuiScale();
		float toMc = (gs * uiScale) * width / (float) screenW;

		float boxX = previewX + PAD;
		float boxY = previewY + TOPBAR_H + PAD;
		float boxW = previewW - PAD * 2;
		float boxH = previewH - TOPBAR_H - PAD * 2;
		float slotGap = 12f;
		int count = linked.size();
		float slotH = (boxH - slotGap * (count - 1)) / count;

		Matrix3x2fStack pose = graphics.pose();
		for (int i = 0; i < count; i++) {
			LucentHUD hud = linked.get(i);
			if (hud.getRenderType() != RenderType.MINECRAFT) continue;

			float slotY = boxY + i * (slotH + slotGap);
			float rx = hud.getRenderX();
			float ry = hud.getRenderY();
			float rw = hud.getScaledWidth();
			float rh = hud.getScaledHeight();

			float slotWMc = boxW * toMc;
			float slotHMc = slotH * toMc;
			float slotCxMc = (boxX + boxW / 2f) * toMc;
			float slotCyMc = (slotY + slotH / 2f) * toMc;
			float padMc = 24f * toMc;

			float fitScale = (rw > 0 && rh > 0)
					? Math.min(1f, Math.min((slotWMc - padMc) / rw, (slotHMc - padMc) / rh))
					: 1f;

			graphics.enableScissor(
					(int) Math.floor((boxX + 4f) * toMc),
					(int) Math.floor((slotY + 4f) * toMc),
					(int) Math.ceil((boxX + boxW - 4f) * toMc),
					(int) Math.ceil((slotY + slotH - 4f) * toMc)
			);
			pose.pushMatrix();
			pose.translate(slotCxMc, slotCyMc);
			pose.scale(fitScale, fitScale);
			pose.translate(-(rx + rw / 2f), -(ry + rh / 2f));
			hud.preview(graphics);
			pose.popMatrix();
			graphics.disableScissor();
		}
	}

	private void renderSidebar() {
		int ix = winX + PAD;

		if (moduleManager.getTitleFont() == null) moduleManager.setTitleFont(Fonts.PRETENDARD_SEMIBOLD);
		int titleColor = moduleManager.isThemeColor() ? UIColors.ACCENT_BLUE : moduleManager.getTitleColor();
		SkijaRenderer.text(moduleManager.getTitle(), ix, winY + 26f, moduleManager.getTitleFont(), titleColor, moduleManager.getTitleSize());

		int sy = winY + 44;

		sy += 36;
		SkijaRenderer.text("MOD CONFIG", ix, sy, Fonts.PRETENDARD_SEMIBOLD, UIColors.MUTED, 10f);
		sy += 16;
		sy = sidebarItem(ix, sy, ICON_HOME, L10n.translate("lucent.sidebar.mods"), currentSidebarPage.equals("Mods"));
		sy = sidebarItem(ix, sy, ICON_ACCOUNT, L10n.translate("lucent.sidebar.profiles"), currentSidebarPage.equals("Profiles"));

		sy += 16;
		SkijaRenderer.text("PERSONALIZATION", ix, sy, Fonts.PRETENDARD_SEMIBOLD, UIColors.MUTED, 10f);
		sy += 16;
		sy = sidebarItem(ix, sy, ICON_PALETTE, L10n.translate("lucent.sidebar.themes"), currentSidebarPage.equals("Themes"));
		sy = sidebarItem(ix, sy, ICON_SETTINGS, L10n.translate("lucent.sidebar.preferences"), currentSidebarPage.equals("Preferences"));

		int bY = winY + WINDOW_H - 100;
		sidebarItem(ix, bY, ICON_MOSAIC, L10n.translate("lucent.sidebar.edithud"), false);
		sidebarItem(ix, bY + 38, ICON_LOGOUT, L10n.translate("lucent.sidebar.close"), false);
	}

	private int sidebarItem(int x, int y, String iconText, String label, boolean active) {
		final int itemH = 34;
		if (active) {
			SkijaRenderer.rect(winX + 12, y, SIDEBAR_W - 24, itemH, UIColors.SIDEBAR_SEL, 8f);
			SkijaRenderer.rect(winX + 12, y + 6, 3, itemH - 12, UIColors.ACCENT_BLUE, 1.5f);
		}
		int fg = active ? UIColors.TEXT_PRIMARY : UIColors.TEXT_SECONDARY;
		SkijaRenderer.text(iconText, x + 4, y + 8f, Fonts.MATERIAL_ICONS_ROUND, fg, 18f);
		SkijaRenderer.text(label, x + 30, y + 10f, Fonts.PRETENDARD_MEDIUM, fg, 14f);
		return y + itemH + 2;
	}

//	private int sidebarItem(int x, int y, Image icon, String label, boolean active) {
//		final int itemH = 34;
//		if (active) {
//			SkijaRenderer.rect(winX + 12, y, SIDEBAR_W - 24, itemH, UIColors.SIDEBAR_SEL, 8f);
//			SkijaRenderer.rect(winX + 12, y + 6, 3, itemH - 12, UIColors.ACCENT_BLUE, 1.5f);
//		}
//		int fg = active ? UIColors.TEXT_PRIMARY : UIColors.TEXT_SECONDARY;
//		SkijaRenderer.image(icon, x + 4, y + (itemH - 16) / 2f, 16);
//		SkijaRenderer.text(label, x + 30, y + 10f, Fonts.PRETENDARD_MEDIUM, fg, 14f);
//		return y + itemH + 2;
//	}

	private void renderTopBar() {
		int cx = contentX + PAD;

		boolean canGoBack = !history.isEmpty();
		boolean canGoForward = !forwardHistory.isEmpty();

		int backColor = canGoBack ? UIColors.TEXT_PRIMARY : UIColors.MUTED;
		int fwdColor = canGoForward  ? UIColors.TEXT_PRIMARY : UIColors.MUTED;

		SkijaRenderer.text("←", cx, winY + 26f,  Fonts.PRETENDARD_MEDIUM, backColor, 20f);
		SkijaRenderer.text("→", cx + 32, winY + 26f,  Fonts.PRETENDARD_MEDIUM, fwdColor, 20f);

		String title = currentSidebarPage;
		if (currentSidebarPage.equals("Mods") && currentModSettings != null) title = L10n.translate(currentModSettings.name);
		else title = L10n.translate(title); // Sidebar page names might also be translatable or handled by keys
		SkijaRenderer.text(title, cx + 70, winY + 25f,  Fonts.PRETENDARD_SEMIBOLD, UIColors.TEXT_PRIMARY, 22f);
	}

	private void renderSearchBarBg() {
		int bw = 200, bh = 32;
		int bx = winX + WINDOW_W - PAD - bw;
		int by = winY + (TOPBAR_H - bh) / 2;

		SkijaRenderer.rect(bx, by, bw, bh, UIColors.SEARCHBAR_BG, 8f);
		SkijaRenderer.outlineRect(bx, by, bw, bh, 1, searchFocused ? UIColors.ACCENT_BLUE : UIColors.ITEM_BORDER, 8f);
		SkijaRenderer.text(ICON_SEARCH, bx + 10, by + 8f, Fonts.MATERIAL_ICONS_ROUND, UIColors.TEXT_SECONDARY, 18f);

		if (searchField != null) {
			String txt = searchField.getValue();
			float textY = by + (bh - 14f) / 2f;

			float textAreaX = bx + 34;
			float textAreaW = bw - 34 - 8;

			if (txt.isEmpty() && !searchFocused) {
				SkijaRenderer.pushScissor((int) textAreaX, by, (int) textAreaW, bh);
				SkijaRenderer.text(L10n.translate("lucent.search.placeholder"), textAreaX, textY, Fonts.PRETENDARD_MEDIUM, UIColors.TEXT_SECONDARY, 14f);
				SkijaRenderer.popScissor();
			} else {
				int cpos = searchField.getCursorPosition();
				String beforeCursor = txt.substring(0, Math.min(cpos, txt.length()));
				float cursorX = SkijaRenderer.textWidth(beforeCursor, Fonts.PRETENDARD_MEDIUM, 14f);

				float scrollX = 0f;
				if (cursorX > textAreaW) scrollX = cursorX - textAreaW + 4f;

				SkijaRenderer.pushScissor((int) textAreaX, by, (int) textAreaW, bh);
				SkijaRenderer.text(txt, textAreaX - scrollX, textY, Fonts.PRETENDARD_MEDIUM, UIColors.TEXT_PRIMARY, 14f);

				if (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0) {
					float cx = textAreaX + cursorX - scrollX;
					SkijaRenderer.rect(cx + 1f, textY - 1f, 1.5f, 16f, UIColors.TEXT_PRIMARY, 0f);
				}
				SkijaRenderer.popScissor();
			}
		}
	}

	private void renderCategoryTabs() {
		List<String> cats = getCategories();

		float cx = contentX + PAD;
		float cy = contentY; 

		for (String cat : cats) {
			String translatedCat = L10n.translate(cat);
			float tw = SkijaRenderer.textWidth(translatedCat, Fonts.PRETENDARD_MEDIUM, 13f);
			boolean active = cat.equals(currentCategory);

			int bg = active ? UIColors.ACCENT_BLUE : UIColors.TAB_BG;
			int fg = active ? UIColors.getContrastText(bg) : 0xFFCCCCCC;

			int padX = 16;
			int tabW = (int)(tw + padX * 2);
			int tabH = 28;

			SkijaRenderer.rect(cx, cy, tabW, tabH, bg, 8f);
			float textY = cy + (tabH - 13f) / 2f;
			SkijaRenderer.text(translatedCat, cx + padX, textY, Fonts.PRETENDARD_MEDIUM, fg, 13f);

			cx += tabW + 8f; 
		}
	}

	private void renderSettingsHeader() {
		int sx = contentX + PAD;
		float hy = contentY - (float) scrollOffset;

		if (hy > scissorY - 80 && hy < scissorY + scissorH) {
			SkijaRenderer.text(L10n.translate(currentModSettings.name), sx, hy, Fonts.PRETENDARD_SEMIBOLD, UIColors.TEXT_PRIMARY, 26f);
			SkijaRenderer.text(L10n.translate(currentModSettings.description), sx, hy + 32, Fonts.PRETENDARD, UIColors.TEXT_SECONDARY, 14f);
		}
	}

	private List<String> cachedCategories = null;

	private List<String> getCategories() {
		if (cachedCategories != null) return cachedCategories;
		List<String> cats = new ArrayList<>();
		cats.add("All");
		for (Mod m : moduleManager.modules) if (!cats.contains(m.category)) cats.add(m.category);
		cachedCategories = cats;
		return cats;
	}

	private void renderScrollbar(float smx, float smy) {
		float trackX = contentX + contentW - SCROLLBAR_W - 4;
		float trackY = scissorY + 4;
		float trackH = scissorH - 8;
		float thumbH   = 40f;
		float thumbT   = trackY + (float)(scrollOffset / maxScroll) * (trackH - thumbH);

		boolean hovSb  = smx >= trackX - 2 && smx <= trackX + SCROLLBAR_W + 2 && smy >= trackY && smy <= trackY + trackH;
		int thumbColor = (scrollbarDragging || hovSb) ? 0x80FFFFFF : 0x4DFFFFFF;
		SkijaRenderer.rect(trackX, thumbT, SCROLLBAR_W, thumbH, thumbColor, 3f);
	}

	private boolean isScrollbarHit(float smx, float smy) {
		if (maxScroll <= 0) return false;
		float trackX = contentX + contentW - SCROLLBAR_W - 4;
		float trackY = scissorY + 4;
		float trackH = scissorH - 8;
		// 클릭 판정 범위를 넉넉하게 좌우 10px씩 잡음
		return smx >= trackX - 10 && smx <= trackX + SCROLLBAR_W + 10 && smy >= trackY && smy <= trackY + trackH;
	}

	private float scrollbarThumbOffset(float smy) {
		float trackY = scissorY + 4;
		float trackH = scissorH - 8;
		float thumbH = 40f; // 고정 크기
		float clickY = smy - trackY - thumbH / 2f;
		return (float) UAnimation.clamp((double)(clickY / (trackH - thumbH)) * maxScroll, 0, maxScroll);
	}

	private boolean shouldSkipOverlay(UIWidget widget) {
		if (widget instanceof Selector selector) {
			return !selector.isOpen() && selector.getDropdownAnim() <= 0.01f;
		}
		if (widget instanceof ColorPickerButton colorPickerButton && !colorPickerButton.isPickerOpen()) return true;
		return false;
	}

	private class IconButtonWidget extends UIWidget {

		private final String iconText;
		private final Image iconImage;
		private final Runnable onClick;
		private float hoverAnim = 0.0f;

		public IconButtonWidget(int x, int y, int size, String iconText, Runnable onClick) {
			super(x, y, size, size);
			this.iconText = iconText;
			this.iconImage = null;
			this.onClick = onClick;
		}

		public IconButtonWidget(int x, int y, int size, Image iconImage, Runnable onClick) {
			super(x, y, size, size);
			this.iconText = null;
			this.iconImage = iconImage;
			this.onClick = onClick;
		}

		@Override
		protected void renderWidget(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
			hoverAnim = UAnimation.stepProgress(hoverAnim, isMouseOver(mx, my), 12.0f, delta);

			if (iconImage != null) {
				float is = 26f + hoverAnim * 2f;
				//SkijaRenderer.image(iconImage, x + (width - is) / 2f, y + (height - is) / 2f, is, is, 0.85f + hoverAnim * 0.15f);
				SkijaRenderer.image(iconImage, x + (width - is) / 2f, y + (height - is) / 2f, is, is, 0f, 0.85f + hoverAnim * 0.15f);

			} else if (iconText != null) {
				float is = 28f + hoverAnim * 2f;
				int color = hoverAnim > 0 ? UIColors.PURE_WHITE : UIColors.withAlpha(UIColors.PURE_WHITE, 190);
				SkijaRenderer.text(iconText, x + (width - is) / 2f, y + (height - is) / 2f + 2f, Fonts.MATERIAL_ICONS_ROUND, color, is);
			}
		}

		@Override
		public boolean mouseClicked(double mx, double my, int btn) {
			if (btn == 0 && isMouseOver(mx, my)) {
				if (onClick != null) onClick.run();
				return true;
			}
			return false;
		}

	}

}