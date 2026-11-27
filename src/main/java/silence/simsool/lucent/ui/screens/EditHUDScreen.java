package silence.simsool.lucent.ui.screens;

import static silence.simsool.lucent.Lucent.mc;

import java.util.List;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import silence.simsool.lucent.Lucent;
import silence.simsool.lucent.config.LucentConfig;
import silence.simsool.lucent.config.ModManager;
import silence.simsool.lucent.config.api.LucentAPI;
import silence.simsool.lucent.general.enums.Align;
import silence.simsool.lucent.general.enums.RenderType;
import silence.simsool.lucent.general.models.abstracts.LucentHUD;
import silence.simsool.lucent.general.models.abstracts.Mod;
import silence.simsool.lucent.general.utils.useful.UDisplay;
import silence.simsool.lucent.general.utils.useful.UMouse;
import silence.simsool.lucent.general.utils.useful.UScreen;
import silence.simsool.lucent.init.PremiumCosmetics;
import silence.simsool.lucent.ui.manager.LucentResourceManager;
import silence.simsool.lucent.ui.utils.UAnimation;
import silence.simsool.lucent.ui.utils.UIColors;
import silence.simsool.lucent.ui.utils.URender;
import silence.simsool.lucent.ui.utils.skija.Fonts;
import silence.simsool.lucent.ui.utils.skija.SkijaRenderer;

public class EditHUDScreen extends Screen {

	private final static int SNAP_PX	    = 10; // Detection range for magnetic snapping
	private final static int GRID_PX	    = 2; // Movement step increment (Grid size)
	private final static int C_BORDER       = 0x4DFFFFFF;
	private final static int C_BORDER_HOV   = 0x80FFFFFF;
	private final static int C_SCALE_BORDER = 0xCCFFFFFF;
	private final static int C_SELECTED_BORDER = 0xFF60A5FA;
	private final static int C_FILL         = 0x1AFFFFFF;
	private final static int C_TOOLTIP_BG   = 0xF01A1A1E;
	private final static int C_TEXT         = 0xFFFFFFFF;
	private final static int C_TEXT_DIM     = 0xFF9CA3AF;
	private final static int C_TEXT_ACCENT  = 0xFF60A5FA;
	private final static int C_MENU_BG      = 0xF01A1A1E;

	private final static String ICON_MOSAIC       = "\uE660";
	private final static String ICON_IDENTITY     = "\uF19E";
	private final static String ICON_ALIGN_LEFT   = "\uE236";
	private final static String ICON_ALIGN_CENTER = "\uE234";
	private final static String ICON_ALIGN_RIGHT  = "\uE237";
	private final static String ICON_RESET        = "\uE5D5";
	private final static String ICON_DELETE       = "\uE872";
	private final static String ICON_SETTINGS     = "\uE8B8";

	private LucentHUD draggingMove  = null;
	private LucentHUD draggingScale = null;
	private LucentHUD selectedHud   = null;
	private int draggingScaleHandle = -1; // 0:TL, 1:TR, 2:BL, 3:BR
	private float dragOffsetX, dragOffsetY;
	private float scaleDragStartX, scaleDragStartY, scaleDragBaseScale;

	private LucentHUD contextMenuHud = null;
	private float contextMenuX, contextMenuY;

	private final boolean showModsButton;

	private long startTime = -1L;
	private long closeStartTime = -1L;
	private boolean closing = false;

	private final ModManager parentManager;

	public EditHUDScreen() {
		this(null);
	}

	public EditHUDScreen(ModManager parentManager) {
		super(Component.literal("Edit HUD"));
		this.parentManager = parentManager;
		this.showModsButton = true;
		LucentHUD.isEditHudOpen = true;
		PremiumCosmetics.isPreviewActive = false;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		if (LucentConfig.openAnimation && !closing) {
			closing = true;
			closeStartTime = System.currentTimeMillis();
		} else exit();
	}

	private void exit() {
		super.onClose();
	}

	@Override
	public void removed() {
		super.removed();
		LucentHUD.isEditHudOpen = false;
		LucentAPI.getHUDManager().save();
	}

	@Override
	protected void init() {
		super.init();

		ModManager.cleanupUnusedProfiles();
		LucentResourceManager.loadLucentIcons();
		LucentAPI.getHUDManager().ensureVisibleOnScreen();

		this.startTime = System.currentTimeMillis();
		this.closing = false;
		this.closeStartTime = -1L;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
		if (Lucent.preview) {
			URender.drawImage(ctx, Lucent.PREVIEW_BACKGROUND, 0, 0, width, height);
		}
		ctx.fill(0, 0, width, height, 0x11000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
		float animP;
		if (LucentConfig.openAnimation) {
			if (closing) {
				if (closeStartTime == -1L) closeStartTime = System.currentTimeMillis();
				float elapsed = (float) (System.currentTimeMillis() - closeStartTime);
				animP = 1f - Math.min(1f, elapsed / 300f);
				if (animP <= 0f) {
					exit();
					return;
				}
			} else {
				float elapsed = (float) (System.currentTimeMillis() - startTime);
				animP = Math.min(1f, elapsed / 450f);
			}
		} else {
			animP = 1f;
			if (closing) {
				exit();
				return;
			}
		}

		if (selectedHud != null && !selectedHud.isEnabled()) {
			selectedHud = null;
		}

		int dimAlpha = LucentConfig.openAnimation ? (int) (UAnimation.clamp(animP * 1.5f, 0, 1) * 0x88) : 0x88;
		guiGraphics.fill(0, 0, width, height, (dimAlpha << 24));

		for (LucentHUD hud : LucentAPI.getHUDManager().getHUDs()) {
			if (hud.isEnabled() && hud.getRenderType() == RenderType.MINECRAFT) {
				hud.preview(guiGraphics);
			}
		}
		SkijaRenderer.draw(guiGraphics, 0, 0, width, height, () -> {
			float gs = SkijaRenderer.getStandardGuiScale();

			SkijaRenderer.push();
			SkijaRenderer.scale(gs, gs);

			if (LucentConfig.openAnimation) {
				SkijaRenderer.globalAlpha(UAnimation.clamp(animP * 1.5f, 0, 1));
			}

			for (LucentHUD hud : LucentAPI.getHUDManager().getHUDs()) {
				if (hud.isEnabled() && hud.getRenderType() == RenderType.SKIJA) {
					hud.preview(guiGraphics);
				}
			}
			renderOverlay(animP);

			SkijaRenderer.pop();
		});
		super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (verticalAmount == 0) return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);

		float gs = SkijaRenderer.getStandardGuiScale();
		float vw = UDisplay.getScreenWidth() / gs;
		float vh = UDisplay.getScreenHeight() / gs;
		float mx = UMouse.getSkijaScaledX(1f);
		float my = UMouse.getSkijaScaledY(1f);
		List<LucentHUD> huds = LucentAPI.getHUDManager().getHUDs();

		for (int i = huds.size() - 1; i >= 0; i--) {
			LucentHUD hud = huds.get(i);
			if (hud.isEnabled() && isInsideHud(hud, mx, my, vw, vh)) {
				float diff = verticalAmount > 0 ? 0.1f : -0.1f;
				hud.scale = LucentHUD.clampScale(hud.scale + diff);
				clampHudToScreen(hud, vw, vh);
				selectedHud = hud;
				LucentAPI.getHUDManager().save();
				return true;
			}
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
		int button = event.button();
		float gs   = SkijaRenderer.getStandardGuiScale();
		float vw   = UDisplay.getScreenWidth()  / gs;
		float vh   = UDisplay.getScreenHeight() / gs;
		float mx   = UMouse.getSkijaScaledX(1f);
		float my   = UMouse.getSkijaScaledY(1f);

		// 컨텍스트 메뉴 처리
		if (contextMenuHud != null) {
			handleContextMenuClick(mx, my);
			contextMenuHud = null;
			return true;
		}

		List<LucentHUD> huds = LucentAPI.getHUDManager().getHUDs();

		if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			for (int i = huds.size() - 1; i >= 0; i--) {
				LucentHUD hud = huds.get(i);
				if (!hud.isEnabled()) continue;

				int handle = getHandleUnderMouse(hud, mx, my, vw, vh);
				if (handle != -1) {
					selectedHud         = hud;
					draggingScale       = hud;
					draggingScaleHandle = handle;
					scaleDragStartX     = mx;
					scaleDragStartY     = my;
					scaleDragBaseScale  = hud.scale;
					return true;
				}
				if (isInsideInner(hud, mx, my, vw, vh)) {
					selectedHud  = hud;
					draggingMove = hud;
					dragOffsetX  = mx - hud.x * vw;
					dragOffsetY  = my - hud.y * vh;
					return true;
				}
			}

			selectedHud = null;

			if (showModsButton) {
				float bw = 164f, bh = 48f;
				float bx = (vw - bw) / 2f, by = ((vh - bh) / 2f);
				float sideS = 48f, gap = 10f;

				// Center Mods Button
				if (mx >= bx && mx <= bx + bw && my >= by && my <= by + bh) {
					UScreen.setScreenMC(new ConfigScreen(parentManager != null ? parentManager : Lucent.config));
					return true;
				}

				// Left Button
				if (mx >= bx - sideS - gap && mx <= bx - gap && my >= by && my <= by + sideS) {
					UScreen.setScreenMC(new ConfigScreen(parentManager != null ? parentManager : Lucent.config));
					return true;
				}

				// Right Button (Cosmetics)
				if (mx >= bx + bw + gap && mx <= bx + bw + gap + sideS && my >= by && my <= by + sideS) {
					UScreen.setScreenMC(new CosmeticsScreen(parentManager != null ? parentManager : Lucent.config));
					return true;
				}
			}
		}
		else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			for (int i = huds.size() - 1; i >= 0; i--) {
				LucentHUD hud = huds.get(i);
				if (hud.isEnabled() && isInsideHud(hud, mx, my, vw, vh)) {
					selectedHud    = hud;
					contextMenuHud = hud;
					contextMenuX   = mx;
					contextMenuY   = my;
					return true;
				}
			}
		}
		return super.mouseClicked(event, isDoubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			if (draggingMove != null || draggingScale != null) LucentAPI.getHUDManager().save();
			draggingMove  = null;
			draggingScale = null;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double mouseX, double mouseY) {
		if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseDragged(event, mouseX, mouseY);

		float gs = SkijaRenderer.getStandardGuiScale();
		float vw = UDisplay.getScreenWidth()  / gs;
		float vh = UDisplay.getScreenHeight() / gs;
		float mx = UMouse.getSkijaScaledX(1f);
		float my = UMouse.getSkijaScaledY(1f);

		if (draggingMove != null) {
			boolean shiftDown = isShiftDown();
			float rawX = mx - dragOffsetX, rawY = my - dragOffsetY;

			// 4px 그리드로 이동
			float snappedX = (float)(Math.round(rawX / GRID_PX) * GRID_PX);
			float snappedY = (float)(Math.round(rawY / GRID_PX) * GRID_PX);

			float scaledW = getHudW(draggingMove, vw);
			float scaledH = getHudH(draggingMove, vh);

			float minRx = 0, maxRx = Math.max(0f, vw - scaledW);
			float minRy = 0, maxRy = Math.max(0f, vh - scaledH);

			float renderX;
			switch (draggingMove.alignment) {
				case CENTER -> {
					renderX = snappedX - scaledW / 2f;
					if (renderX < minRx) snappedX = scaledW / 2f;
					else if (renderX > maxRx) snappedX = maxRx + scaledW / 2f;
				}
				case RIGHT -> {
					renderX = snappedX - scaledW;
					if (renderX < minRx) snappedX = scaledW;
					else if (renderX > maxRx) snappedX = maxRx + scaledW;
				}
				default -> { // LEFT
					snappedX = UAnimation.clamp(snappedX, minRx, maxRx);
				}
			}
			snappedY = UAnimation.clamp(snappedY, minRy, maxRy);

			// Shift 키를 누르면 자석 비활성
			if (!shiftDown) {
				float hcx_raw = switch (draggingMove.alignment) {
					case CENTER -> snappedX;
					case RIGHT  -> snappedX - scaledW / 2f;
					default     -> snappedX + scaledW / 2f;
				};
				float hcy_raw = snappedY + scaledH / 2f;

				if (Math.abs(hcx_raw - vw / 2f) < SNAP_PX) {
					switch (draggingMove.alignment) {
						case CENTER -> snappedX = vw / 2f;
						case RIGHT  -> snappedX = vw / 2f + scaledW / 2f;
						default     -> snappedX = vw / 2f - scaledW / 2f;
					}
				}
				if (Math.abs(hcy_raw - vh / 2f) < SNAP_PX) snappedY = vh / 2f - scaledH / 2f;

				for (LucentHUD other : LucentAPI.getHUDManager().getHUDs()) {
					if (!other.isEnabled() || other == draggingMove) continue;

					float orx = getHudX(other, vw), ory = getHudY(other, vh);
					float orw = getHudW(other, vw), orh = getHudH(other, vh);
					float ohcx = orx + orw / 2f;
					float ohcy = ory + orh / 2f;

					// Current renderX with snappedX
					float curRx;
					switch (draggingMove.alignment) {
						case CENTER: curRx = snappedX - scaledW / 2f;break;
						case RIGHT:  curRx = snappedX - scaledW;      break;
						default:     curRx = snappedX;                break;
					}

					// Snap X
					if (Math.abs(curRx - orx) < SNAP_PX) {
						switch (draggingMove.alignment) {
							case CENTER -> snappedX = orx + scaledW / 2f;
							case RIGHT  -> snappedX = orx + scaledW;
							default     -> snappedX = orx;
						}
					} else if (Math.abs((curRx + scaledW / 2f) - ohcx) < SNAP_PX) {
						switch (draggingMove.alignment) {
							case CENTER -> snappedX = ohcx;
							case RIGHT  -> snappedX = ohcx + scaledW / 2f;
							default     -> snappedX = ohcx - scaledW / 2f;
						}
					} else if (Math.abs((curRx + scaledW) - (orx + orw)) < SNAP_PX) {
						switch (draggingMove.alignment) {
							case CENTER -> snappedX = orx + orw - scaledW / 2f;
							case RIGHT  -> snappedX = orx + orw;
							default     -> snappedX = orx + orw - scaledW;
						}
					} else if (Math.abs((curRx + scaledW) - orx) < SNAP_PX) {
						switch (draggingMove.alignment) {
							case CENTER -> snappedX = orx - scaledW / 2f;
							case RIGHT  -> snappedX = orx;
							default     -> snappedX = orx - scaledW;
						}
					} else if (Math.abs(curRx - (orx + orw)) < SNAP_PX) {
						switch (draggingMove.alignment) {
							case CENTER -> snappedX = orx + orw + scaledW / 2f;
							case RIGHT  -> snappedX = orx + orw + scaledW;
							default     -> snappedX = orx + orw;
						}
					}

					// Snap Y
					if (Math.abs(snappedY - ory) < SNAP_PX) snappedY = ory;
					else if (Math.abs((snappedY + scaledH / 2f) - ohcy) < SNAP_PX) snappedY = ohcy - scaledH / 2f;
					else if (Math.abs((snappedY + scaledH) - (ory + orh)) < SNAP_PX) snappedY = ory + orh - scaledH;
					else if (Math.abs((snappedY + scaledH) - ory) < SNAP_PX) snappedY = ory - scaledH;
					else if (Math.abs(snappedY - (ory + orh)) < SNAP_PX) snappedY = ory + orh;
				}
			}

			draggingMove.x = snappedX / vw;
			draggingMove.y = snappedY / vh;
			return true;
		}

		if (draggingScale != null) {
			float deltaX = mx - scaleDragStartX;
			float deltaY = my - scaleDragStartY;

			if (draggingScaleHandle == 0 || draggingScaleHandle == 2) deltaX = -deltaX;

			if (draggingScaleHandle == 0 || draggingScaleHandle == 1) deltaY = -deltaY;

			float diff = (deltaX + deltaY) / 100f;
			draggingScale.scale = LucentHUD.clampScale(scaleDragBaseScale + diff);
			clampHudToScreen(draggingScale, vw, vh);
			return true;
		}

		return super.mouseDragged(event, mouseX, mouseY);
	}

	@Override
	public boolean keyPressed(KeyEvent input) {
		if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
			this.onClose();
			return true;
		}

		if (selectedHud != null) {
			boolean shift = isShiftDown();
			float step = shift ? 5f : 1f;

			float gs = SkijaRenderer.getStandardGuiScale();
			float vw = UDisplay.getScreenWidth()  / gs;
			float vh = UDisplay.getScreenHeight() / gs;

			float curRx = getHudX(selectedHud, vw);
			float curRy = getHudY(selectedHud, vh);
			float scaledW = getHudW(selectedHud, vw);
			float scaledH = getHudH(selectedHud, vh);

			float dx = 0, dy = 0;
			switch (input.key()) {
				case GLFW.GLFW_KEY_LEFT -> dx = -step;
				case GLFW.GLFW_KEY_RIGHT -> dx = step;
				case GLFW.GLFW_KEY_UP -> dy = -step;
				case GLFW.GLFW_KEY_DOWN -> dy = step;
			}

			if (dx != 0 || dy != 0) {
				float newRx = UAnimation.clamp(curRx + dx, 0, Math.max(0f, vw - scaledW));
				float newRy = UAnimation.clamp(curRy + dy, 0, Math.max(0f, vh - scaledH));

				float anchorX = switch (selectedHud.alignment) {
					case CENTER -> newRx + scaledW / 2f;
					case RIGHT  -> newRx + scaledW;
					default     -> newRx;
				};
				selectedHud.x = anchorX / vw;
				selectedHud.y = newRy / vh;
				LucentAPI.getHUDManager().save();
				return true;
			}
		}

		if (input.key() == GLFW.GLFW_KEY_DELETE) {
			LucentHUD target = selectedHud;
			if (target == null) {
				float gs = SkijaRenderer.getStandardGuiScale();
				float vw = UDisplay.getScreenWidth() / gs;
				float vh = UDisplay.getScreenHeight() / gs;
				float mx = UMouse.getSkijaScaledX(1f);
				float my = UMouse.getSkijaScaledY(1f);
				List<LucentHUD> huds = LucentAPI.getHUDManager().getHUDs();
				for (int i = huds.size() - 1; i >= 0; i--) {
					LucentHUD h = huds.get(i);
					if (h.isEnabled() && isInsideHud(h, mx, my, vw, vh)) {
						target = h;
						break;
					}
				}
			}
			if (target != null) {
				target.disable();
				LucentAPI.getHUDManager().save();
				if (selectedHud == target) selectedHud = null;
				return true;
			}
		}

		return super.keyPressed(input);
	}

	private void renderOverlay(float animP) {
		float gs  = SkijaRenderer.getStandardGuiScale();
		float vw  = UDisplay.getScreenWidth()  / gs;
		float vh  = UDisplay.getScreenHeight() / gs;
		float mx  = UMouse.getSkijaScaledX(1f);
		float my  = UMouse.getSkijaScaledY(1f);

		for (LucentHUD hud : LucentAPI.getHUDManager().getHUDs()) {
			if (hud.isEnabled()) drawHudBorder(hud, mx, my, vw, vh);
		}

		drawCrosshair(vw, vh);

		if (draggingMove == null && draggingScale == null && contextMenuHud == null) {
			for (LucentHUD hud : LucentAPI.getHUDManager().getHUDs()) {
				if (hud.isEnabled() && isInsideHud(hud, mx, my, vw, vh)) {
					drawTooltip(hud, mx, my, vw, vh);
					break;
				}
			}
		}
		if (showModsButton)  drawModsButton(vw, vh, mx, my, animP);
		if (draggingScale != null) drawScaleBadge(draggingScale, vw, vh);
		if (contextMenuHud != null) drawContextMenu(vw, vh);
	}

	private void drawModsButton(float vw, float vh, float mx, float my, float animP) {
		float bw = 164f, bh = 48f;
		float bx = (vw - bw) / 2f, by = ((vh - bh) / 2f);
		int round = 8;
		float sideS = 48f;
		float gap = 10f;

		float logoY = by - 100;
		// Staggered progress based on animP
		float logoP = UAnimation.clamp(animP * 1.4f, 0f, 1f);
		float btn1P = UAnimation.clamp((animP - 0.15f) * 1.5f, 0f, 1f);
		float btn2P = UAnimation.clamp((animP - 0.3f) * 1.5f, 0f, 1f);
		float btn3P = UAnimation.clamp((animP - 0.45f) * 1.5f, 0f, 1f);

		float logoEase = UAnimation.Easing.spring(logoP);
		float alpha = UAnimation.clamp(logoP * 2f, 0f, 1f);

		// 1. Logo Pop
		SkijaRenderer.push();
		SkijaRenderer.translate(vw / 2f, logoY);
		SkijaRenderer.scale(0.7f + 0.3f * logoEase, 0.7f + 0.3f * logoEase);
		drawBrandLogo(0, 0, alpha);
		SkijaRenderer.pop();

		// 2. Buttons Staggered Slide
		if (btn1P > 0) {
			float e = UAnimation.Easing.spring(btn1P);
			drawIconButton(bx - sideS - gap - (1f - e) * 60f, by, sideS, sideS, ICON_MOSAIC, mx, my, btn1P);
		}
		if (btn3P > 0) {
			float e = UAnimation.Easing.spring(btn3P);
			drawIconButton(bx + bw + gap + (1f - e) * 60f, by, sideS, sideS, ICON_IDENTITY, mx, my, btn3P);
		}
		if (btn2P > 0) {
			float e = UAnimation.Easing.spring(btn2P);
			float curBy = by + (1f - e) * 40f;

			boolean hov = mx >= bx && mx <= bx + bw && my >= curBy && my <= curBy + bh;
			int bg = UIColors.withAlpha(hov ? UIColors.CARD_HOVER : UIColors.CARD_BG, (int) (180 * btn2P));

			SkijaRenderer.rect(bx, curBy, bw, bh, bg, round);
			SkijaRenderer.outlineRect(bx, curBy, bw, bh, 1.5f, UIColors.withAlpha(0xFFFFFFFF, (int) ((hov ? 60 : 30) * btn2P)), round);

			int size = 18;
			float tw = SkijaRenderer.textWidth("M O D S", Fonts.PRETENDARD_SEMIBOLD, size);
			SkijaRenderer.text("M O D S", bx + (bw - tw) / 2f, curBy + (bh - size) / 2f + 1, Fonts.PRETENDARD_SEMIBOLD, UIColors.withAlpha(UIColors.PURE_WHITE, (int) ((hov ? 255 : 185) * btn2P)), size);
		}
	}

	private void drawIconButton(float x, float y, float w, float h, String iconText, float mx, float my, float alpha) {
		boolean hov = mx >= x && mx <= x + w && my >= y && my <= y + h;
		int bg = UIColors.withAlpha(hov ? UIColors.CARD_HOVER : UIColors.CARD_BG, (int) (180 * alpha));

		SkijaRenderer.rect(x, y, w, h, bg, 8f);
		SkijaRenderer.outlineRect(x, y, w, h, 1.5f, UIColors.withAlpha(0xFFFFFFFF, (int) ((hov ? 60 : 30) * alpha)), 8f);

		float is = 24f;
		SkijaRenderer.text(iconText, x + (w - is) / 2f + 1f, y + (h - is) / 2f + 1f, Fonts.MATERIAL_ICONS_ROUND, UIColors.withAlpha(UIColors.PURE_WHITE, (int) (255 * alpha)), is);
	}

	private void drawBrandLogo(float cx, float cy, float alpha) {
		float size = 50f;

		SkijaRenderer.outlineCircle(cx, cy, size / 2f + 5, 2.5f, UIColors.withAlpha(UIColors.ACCENT_BLUE, (int) (180 * alpha)));
		SkijaRenderer.circle(cx, cy, size / 2f - 2, UIColors.withAlpha(UIColors.ACCENT_BLUE, (int) (40 * alpha)));

		float fs = 32f;
		float tw = SkijaRenderer.textWidth("LUCENT", Fonts.PRETENDARD_SEMIBOLD, fs);
		SkijaRenderer.text("LUCENT", cx - tw / 2f, cy + 44, Fonts.PRETENDARD_SEMIBOLD, UIColors.withAlpha(UIColors.PURE_WHITE, (int) (255 * alpha)), fs);

		float sfs = 10f;
		float stw = SkijaRenderer.textWidth("U L T I M A T E   C O N F I G", Fonts.PRETENDARD_MEDIUM, sfs);
		SkijaRenderer.text("U L T I M A T E   C O N F I G", cx - stw / 2f, cy + 76, Fonts.PRETENDARD_MEDIUM, UIColors.withAlpha(UIColors.PURE_WHITE, (int) (120 * alpha)), sfs);
	}

	private void drawCrosshair(float vw, float vh) {
		if (draggingMove == null || isShiftDown()) return;

		float cx = vw / 2f;
		float cy = vh / 2f;

		float rx = getHudX(draggingMove, vw), ry = getHudY(draggingMove, vh);
		float rw = getHudW(draggingMove, vw), rh = getHudH(draggingMove, vh);

		float hcx = rx + rw / 2f;
		float hcy = ry + rh / 2f;

		float eps = SNAP_PX;
		boolean matchX = Math.abs(hcx - cx) < eps;
		boolean matchY = Math.abs(hcy - cy) < eps;

		if (matchY) SkijaRenderer.line(0, cy, vw, cy, 1f, UIColors.withAlpha(UIColors.ACCENT_BLUE, 150));
		if (matchX) SkijaRenderer.line(cx, 0, cx, vh, 1f, UIColors.withAlpha(UIColors.ACCENT_BLUE, 150));

		// Requirement 2: Alignment with other HUDs
		for (LucentHUD other : LucentAPI.getHUDManager().getHUDs()) {
			if (!other.isEnabled() || other == draggingMove) continue;

			float orx = getHudX(other, vw), ory = getHudY(other, vh);
			float orw = getHudW(other, vw), orh = getHudH(other, vh);
			float ohcx = orx + orw / 2f;
			float ohcy = ory + orh / 2f;

			// Match X (Left, Center, Right, Edges)
			if (Math.abs(rx - orx) < eps) SkijaRenderer.line(orx, 0, orx, vh, 1f, UIColors.withAlpha(UIColors.ACCENT_BLUE, 100));
			else if (Math.abs(hcx - ohcx) < eps) SkijaRenderer.line(ohcx, 0, ohcx, vh, 1f, UIColors.withAlpha(UIColors.ACCENT_BLUE, 100));
			else if (Math.abs((rx + rw) - (orx + orw)) < eps) SkijaRenderer.line(orx + orw, 0, orx + orw, vh, 1f, UIColors.withAlpha(UIColors.ACCENT_BLUE, 100));
			else if (Math.abs((rx + rw) - orx) < eps) SkijaRenderer.line(orx, 0, orx, vh, 1f, UIColors.withAlpha(UIColors.ACCENT_BLUE, 100));
			else if (Math.abs(rx - (orx + orw)) < eps) SkijaRenderer.line(orx + orw, 0, orx + orw, vh, 1f, UIColors.withAlpha(UIColors.ACCENT_BLUE, 100));

			// Match Y (Top, Center, Bottom, Edges)
			if (Math.abs(ry - ory) < eps) SkijaRenderer.line(0, ory, vw, ory, 1f, UIColors.withAlpha(UIColors.ACCENT_BLUE, 100));
			else if (Math.abs(hcy - ohcy) < eps) SkijaRenderer.line(0, ohcy, vw, ohcy, 1f, UIColors.withAlpha(UIColors.ACCENT_BLUE, 100));
			else if (Math.abs((ry + rh) - (ory + orh)) < eps) SkijaRenderer.line(0, ory + orh, vw, ory + orh, 1f, UIColors.withAlpha(UIColors.ACCENT_BLUE, 100));
			else if (Math.abs((ry + rh) - ory) < eps) SkijaRenderer.line(0, ory, vw, ory, 1f, UIColors.withAlpha(UIColors.ACCENT_BLUE, 100));
			else if (Math.abs(ry - (ory + orh)) < eps) SkijaRenderer.line(0, ory + orh, vw, ory + orh, 1f, UIColors.withAlpha(UIColors.ACCENT_BLUE, 100));
		}

		if (matchX && matchY) SkijaRenderer.outlineCircle(cx, cy, 4f, 2f, UIColors.PURE_WHITE);
	}

	private void drawHudBorder(LucentHUD hud, float mx, float my, float vw, float vh) {
		float rx = getHudX(hud, vw), ry = getHudY(hud, vh);
		float rw = getHudW(hud, vw), rh = getHudH(hud, vh);

		int handleIndex = getHandleUnderMouse(hud, mx, my, vw, vh);
		boolean scaleDrag = draggingScale == hud;
		boolean moveDrag = draggingMove  == hud;

		SkijaRenderer.rect(rx, ry, rw, rh, C_FILL, 3f);

		int bc; float bt;
		if (scaleDrag) {
			bc = C_SCALE_BORDER;
			bt = 2.5f;
		} else if (moveDrag) {
			bc = C_BORDER_HOV;
			bt = 2.0f;
		} else if (handleIndex != -1) {
			bc = C_BORDER_HOV;
			bt = 2.0f;
		} else if (selectedHud == hud) {
			bc = C_SELECTED_BORDER;
			bt = 2.0f;
		} else {
			bc = C_BORDER;
			bt = 1.5f;
		}

		SkijaRenderer.outlineRect(rx, ry, rw, rh, bt, bc, 3f);

		boolean hl = (handleIndex != -1) || scaleDrag;
		drawCornerHandles(rx, ry, rw, rh, hl);
	}

	private void drawCornerHandles(float rx, float ry, float rw, float rh, boolean highlight) {
		int c  = highlight ? C_BORDER_HOV : C_BORDER;
		float hs = 7f, off = hs / 2f;
		SkijaRenderer.rect(rx - off,      ry - off,      hs, hs, c, 1.5f);
		SkijaRenderer.rect(rx + rw - off, ry - off,      hs, hs, c, 1.5f);
		SkijaRenderer.rect(rx - off,      ry + rh - off, hs, hs, c, 1.5f);
		SkijaRenderer.rect(rx + rw - off, ry + rh - off, hs, hs, c, 1.5f);
	}

	private void drawTooltip(LucentHUD hud, float mx, float my, float vw, float vh) {
		// 현재 모니터/창의 실제 픽셀 해상도 기준 좌표 계산
		int screenX = Math.round(hud.x * UDisplay.getScreenWidth());
		int screenY = Math.round(hud.y * UDisplay.getScreenHeight());
		String[] lines = {
			"X: " + screenX + "  Y: " + screenY,
			"Scale: " + String.format("%.1f", hud.scale),
			"Align: " + hud.alignment.displayName()
		};

		float fs = 12f, padX = 10f, padY = 7f, lineH = 15f;
		float tw = 0;
		for (String l : lines) tw = Math.max(tw, SkijaRenderer.textWidth(l, Fonts.PRETENDARD, fs));
		float bw = tw + padX * 2, bh = lineH * lines.length + padY * 2;

		float tx = mx + 14, ty = my + 10;
		if (tx + bw > vw - 4) tx = mx - bw - 6;
		if (ty + bh > vh - 4) ty = vh - bh - 4;
		tx = Math.max(4f, tx);
		ty = Math.max(4f, ty);

		SkijaRenderer.rect(tx, ty, bw, bh, C_TOOLTIP_BG, 6f);
		SkijaRenderer.outlineRect(tx, ty, bw, bh, 1f, UIColors.withAlpha(0xFFFFFFFF, 18), 6f);

		for (int i = 0; i < lines.length; i++) {
			int col = (i == 0) ? C_TEXT : (i == 2 ? C_TEXT_ACCENT : C_TEXT_DIM);
			SkijaRenderer.text(lines[i], tx + padX, ty + padY + i * lineH, Fonts.PRETENDARD, col, fs);
		}

		// Shift 키 안내 텍스트
		boolean shifting = isShiftDown();
		String hintText = shifting ? "[Shift] Snap OFF" : "[Shift] Snap ON";
		int hintColor = shifting ? 0xFFFF1919 : 0xFF19FF05;
		SkijaRenderer.text(hintText, tx + padX, ty + bh + 4, Fonts.PRETENDARD, hintColor, 10f);
	}

	private void drawScaleBadge(LucentHUD hud, float vw, float vh) {
		String label = String.format("%.1f×", hud.scale);
		float fs = 13f;
		float tw = SkijaRenderer.textWidth(label, Fonts.PRETENDARD, fs);
		float bw = tw + 20f, bh = 26f;
		float bx = UAnimation.clamp(getHudX(hud, vw) + getHudW(hud, vw) / 2f - bw / 2f, 4f, Math.max(4f, vw - bw - 4f));
		float by = getHudY(hud, vh) - bh - 8f;
		if (by < 4f) by = getHudY(hud, vh) + getHudH(hud, vh) + 8f;

		SkijaRenderer.rect(bx, by, bw, bh, C_TOOLTIP_BG, 6f);
		SkijaRenderer.rect(bx + 4, by + bh - 2.5f, bw - 8, 2.5f, C_SCALE_BORDER, 1.5f);
		SkijaRenderer.outlineRect(bx, by, bw, bh, 1f, UIColors.withAlpha(C_SCALE_BORDER, 80), 6f);
		SkijaRenderer.text(label, bx + 10, by + (bh - fs) / 2f, Fonts.PRETENDARD, C_TEXT, fs);
	}

	private static String getAlignIcon(Align align) {
		return switch (align) {
			case CENTER -> ICON_ALIGN_CENTER;
			case RIGHT  -> ICON_ALIGN_RIGHT;
			default     -> ICON_ALIGN_LEFT;
		};
	}

	private void drawContextMenu(float vw, float vh) {
		Align[] opts = Align.values();
		float iH = 28f, iW = 140f, pad = 8f;
		// opts + separator + Reset + separator + Delete + separator + Settings
		float totalH = iH * opts.length + 3 * (iH + 5f) + pad * 2;

		float cx = UAnimation.clamp(contextMenuX, 0, vw - iW - 4);
		float cy = UAnimation.clamp(contextMenuY, 0, vh - totalH - 4);

		SkijaRenderer.rect(cx, cy, iW, totalH, C_MENU_BG, 8f);
		SkijaRenderer.outlineRect(cx, cy, iW, totalH, 1f, UIColors.withAlpha(0xFFFFFFFF, 15), 8f);

		float iconSize = 14f;
		float iconX = cx + 12f;
		float textX = cx + 32f;

		for (int i = 0; i < opts.length; i++) {
			Align opt = opts[i];
			float iy  = cy + pad + i * iH;
			boolean selected = contextMenuHud.alignment == opt;

			if (selected) SkijaRenderer.rect(cx + 6, iy + 2, iW - 12, iH - 4, UIColors.withAlpha(UIColors.ACCENT_BLUE, 50), 5f);

			int tc = selected ? UIColors.ACCENT_BLUE : C_TEXT_DIM;
			SkijaRenderer.text(getAlignIcon(opt), iconX, iy + (iH - iconSize) / 2f + 1f, Fonts.MATERIAL_ICONS_ROUND, tc, iconSize);
			SkijaRenderer.text(opt.displayName(), textX, iy + (iH - 11f) / 2f, Fonts.PRETENDARD, tc, 11f);
			if (selected) SkijaRenderer.circle(cx + iW - 14f, iy + iH / 2f, 2.5f, UIColors.ACCENT_BLUE);
		}

		// Separator 1
		float sep1Y = cy + pad + opts.length * iH + 2.5f;
		SkijaRenderer.rect(cx + 8, sep1Y, iW - 16, 1f, UIColors.withAlpha(UIColors.PURE_WHITE, 15));

		// Reset Option
		float resetY = sep1Y + 2.5f;
		SkijaRenderer.text(ICON_RESET, iconX, resetY + (iH - iconSize) / 2f + 1f, Fonts.MATERIAL_ICONS_ROUND, UIColors.PURE_WHITE, iconSize);
		SkijaRenderer.text("Reset", textX, resetY + (iH - 11f) / 2f, Fonts.PRETENDARD, UIColors.PURE_WHITE, 11f);

		// Separator 2
		float sep2Y = resetY + iH + 2.5f;
		SkijaRenderer.rect(cx + 8, sep2Y, iW - 16, 1f, UIColors.withAlpha(UIColors.PURE_WHITE, 15));

		// Delete Option
		float delY = sep2Y + 2.5f;
		SkijaRenderer.text(ICON_DELETE, iconX, delY + (iH - iconSize) / 2f + 1f, Fonts.MATERIAL_ICONS_ROUND, UIColors.RED, iconSize);
		SkijaRenderer.text("Delete", textX, delY + (iH - 11f) / 2f, Fonts.PRETENDARD, UIColors.RED, 11f);

		// Separator 3
		float sep3Y = delY + iH + 2.5f;
		SkijaRenderer.rect(cx + 8, sep3Y, iW - 16, 1f, UIColors.withAlpha(UIColors.PURE_WHITE, 15));

		// Settings Option
		float setY = sep3Y + 2.5f;
		SkijaRenderer.text(ICON_SETTINGS, iconX, setY + (iH - iconSize) / 2f + 1f, Fonts.MATERIAL_ICONS_ROUND, C_TEXT_ACCENT, iconSize);
		SkijaRenderer.text("Settings", textX, setY + (iH - 11f) / 2f, Fonts.PRETENDARD, C_TEXT_ACCENT, 11f);
	}

	private boolean isShiftDown() {
		return GLFW.glfwGetKey(UDisplay.getWindow().handle(), GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
				|| GLFW.glfwGetKey(UDisplay.getWindow().handle(), GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
	}

	private void clampHudToScreen(LucentHUD hud, float vw, float vh) {
		if (vw <= 0f || vh <= 0f) return;
		float rw = getHudW(hud, vw), rh = getHudH(hud, vh);
		float rx = getHudX(hud, vw), ry = getHudY(hud, vh);
		float clampedRx = UAnimation.clamp(rx, 0f, Math.max(0f, vw - rw));
		float clampedRy = UAnimation.clamp(ry, 0f, Math.max(0f, vh - rh));
		if (clampedRx != rx || clampedRy != ry) {
			float anchorX = switch (hud.alignment) {
				case CENTER -> clampedRx + rw / 2f;
				case RIGHT  -> clampedRx + rw;
				default     -> clampedRx;
			};
			hud.x = anchorX / vw;
			hud.y = clampedRy / vh;
		}
	}

	private float getHudX(LucentHUD h, float vw) {
		return h.getRenderX();
	}

	private float getHudY(LucentHUD h, float vh) {
		return h.getRenderY();
	}

	private float getHudW(LucentHUD h, float vw) {
		return h.getScaledWidth();
	}

	private float getHudH(LucentHUD h, float vh) {
		return h.getScaledHeight();
	}

	private boolean isInsideHud(LucentHUD h, float mx, float my, float vw, float vh) {
		float rx = getHudX(h, vw), ry = getHudY(h, vh), rw = getHudW(h, vw), rh = getHudH(h, vh);
		return mx >= rx && mx <= rx + rw && my >= ry && my <= ry + rh;
	}

	private int getHandleUnderMouse(LucentHUD h, float mx, float my, float vw, float vh) {
		float rx = getHudX(h, vw), ry = getHudY(h, vh), rw = getHudW(h, vw), rh = getHudH(h, vh);
		float hs = 10f, off = hs / 2f; // 히트박스는 시각적 크기보다 크게 (10px)
		if (mx >= rx - off      && mx <= rx + off      && my >= ry - off      && my <= ry + off)      return 0;
		if (mx >= rx + rw - off && mx <= rx + rw + off && my >= ry - off      && my <= ry + off)      return 1;
		if (mx >= rx - off      && mx <= rx + off      && my >= ry + rh - off && my <= ry + rh + off) return 2;
		if (mx >= rx + rw - off && mx <= rx + rw + off && my >= ry + rh - off && my <= ry + rh + off) return 3;
		return -1;
	}

	private boolean isInsideInner(LucentHUD h, float mx, float my, float vw, float vh) {
		float rx = getHudX(h, vw), ry = getHudY(h, vh), rw = getHudW(h, vw), rh = getHudH(h, vh);
		return mx > rx && mx < rx + rw && my > ry && my < ry + rh && getHandleUnderMouse(h, mx, my, vw, vh) == -1;
	}

	private void handleContextMenuClick(float mx, float my) {
		if (contextMenuHud == null) return;
		Align[] opts = Align.values();
		float iH = 28f, iW = 140f, pad = 8f;
		float totalH = iH * opts.length + 3 * (iH + 5f) + pad * 2;

		float gs = SkijaRenderer.getStandardGuiScale();
		float vw = UDisplay.getScreenWidth() / gs;
		float vh = UDisplay.getScreenHeight() / gs;
		float cx = UAnimation.clamp(contextMenuX, 0, vw - iW - 4);
		float cy = UAnimation.clamp(contextMenuY, 0, vh - totalH - 4);

		if (mx < cx || mx > cx + iW || my < cy || my > cy + totalH) return;

		float sep1Y = cy + pad + opts.length * iH + 2.5f;
		float resetY = sep1Y + 2.5f;
		float sep2Y = resetY + iH + 2.5f;
		float delY = sep2Y + 2.5f;
		float sep3Y = delY + iH + 2.5f;
		float setY = sep3Y + 2.5f;

		if (my >= setY && my < setY + iH) {
			LucentHUD targetHud = contextMenuHud;
			contextMenuHud = null;
			ModManager mgr = targetHud.getParentManager();
			Mod targetMod = null;
			if (targetHud.moduleClass != null) {
				targetMod = mgr.getModule(targetHud.moduleClass);
				if (targetMod == null) {
					for (LucentHUD h : LucentAPI.getHUDManager().getHUDs()) {
						ModManager candidate = h.getParentManager();
						if (candidate == mgr) continue;
						Mod found = candidate.getModule(targetHud.moduleClass);
						if (found != null) {
							mgr = candidate;
							targetMod = found;
							break;
						}
					}
				}
			}
			if (targetMod != null) mc.setScreenAndShow(new ConfigScreen(mgr, targetMod));
			else mc.setScreenAndShow(new ConfigScreen(mgr));
			return;
		}

		if (my >= delY && my < sep3Y) {
			if (selectedHud == contextMenuHud) selectedHud = null;
			contextMenuHud.disable();
			LucentAPI.getHUDManager().save();
			contextMenuHud = null;
			return;
		}

		if (my >= resetY && my < sep2Y) {
			contextMenuHud.reset();
			LucentAPI.getHUDManager().save();
			contextMenuHud = null;
			return;
		}

		int idx = -1;
		if (my < sep1Y) idx = (int)((my - cy - pad) / iH);
		if (idx >= 0 && idx < opts.length) {
			contextMenuHud.alignment = opts[idx];

			// 화면 밖으로 나가는 것 방지 (필요한 경우에만 보정)
			float rw = getHudW(contextMenuHud, vw), rh = getHudH(contextMenuHud, vh);
			float rx = getHudX(contextMenuHud, vw), ry = getHudY(contextMenuHud, vh);
			boolean changed = false;

			if (rx < 0) { rx = 0; changed = true; }
			else if (rx + rw > vw) { rx = vw - rw; changed = true; }
			if (ry < 0) { ry = 0; changed = true; }
			else if (ry + rh > vh) { ry = vh - rh; changed = true; }

			if (changed) {
				float anchorX = switch (contextMenuHud.alignment) {
					case CENTER -> rx + rw / 2f;
					case RIGHT  -> rx + rw;
					default     -> rx;
				};
				contextMenuHud.x = anchorX / vw;
				contextMenuHud.y = ry / vh;
			}
			LucentAPI.getHUDManager().save();
		}
	}
}