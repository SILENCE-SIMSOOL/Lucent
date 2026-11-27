package silence.simsool.lucent.examplemod.huds;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import silence.simsool.lucent.examplemod.mods.ExampleHUDMod;
import silence.simsool.lucent.general.enums.Align;
import silence.simsool.lucent.general.enums.RenderType;
import silence.simsool.lucent.general.models.abstracts.LucentHUD;
import silence.simsool.lucent.general.utils.useful.UDisplay;
import silence.simsool.lucent.ui.utils.UIColors;
import silence.simsool.lucent.ui.utils.skija.Fonts;
import silence.simsool.lucent.ui.utils.skija.SkijaRenderer;

public class ExampleHUD extends LucentHUD {

	public ExampleHUD() {
		super(
				"lucent_examplehud", // (Required): Name to be saved in the config
				ExampleHUDMod.class, // (Optional): Depends on the activation status of the specified mod class. If no class is specified, isEnabled() and disable() must be overridden.
				0.01f, 0.05f, // (Required): Initial position
				1.0f, // (Required): Initial scale
				Align.LEFT // (Required): Initial alignment
		);
	}

	// (Required): Set the rendering type. Use SKIJA for Skija pipelines (SkijaRenderer); otherwise, use MINECRAFT.
	@Override
	public RenderType getRenderType() {
		return RenderType.SKIJA;
		// return RenderType.MINECRAFT;
	}

	// (Required): Set the hitbox width of this HUD item in the EditHUDScreen.
	@Override
	public float getPreviewWidth() {
		return 160;
	}

	// (Required): Set the hitbox height of this HUD item in the EditHUDScreen.
	@Override
	public float getPreviewHeight() {
		return 24;
	}

	// (Optional): Return a key that changes whenever the HUD's rendered content changes. Return null to redraw every frame.
	@Override
	public Object getRenderCacheKey() {
		int bg = ExampleHUDMod.BackgroundColor != null ? ExampleHUDMod.BackgroundColor.getRGB() : 0;
		int tc = ExampleHUDMod.TextColor != null ? ExampleHUDMod.TextColor.getRGB() : 0;
		String text = ExampleHUDMod.DisplayText != null ? ExampleHUDMod.DisplayText : "";
		return List.of(ExampleHUDMod.ShowBackground, bg, tc, text);
	}

// (Optional): Set the visibility of the HUD rendering. Recommended when conditions other than the module's activation status are needed.
//	@Override
//	public boolean isEnabled() {
//		return Lucent.config.isModuleEnabled(ExampleHUDMod.class) && ChattingMod.AdvancedConfig;
//	}

// (Optional): Set the action to perform when the Delete button is pressed in the HUD menu.
//	@Override
//	public void disable() {
//		Lucent.config.getModule(ExampleHUDMod.class).isEnabled = false;
//	}

	// (Required): Write the logic for HUD rendering.
	@Override
	public void draw(GuiGraphicsExtractor graphics) {
		if (LucentHUD.isEditHudOpen || UDisplay.isDebugScreen()) return;
		String text = (ExampleHUDMod.DisplayText != null && !ExampleHUDMod.DisplayText.isEmpty()) ? ExampleHUDMod.DisplayText : "Hello World";
		renderPanel(graphics, text);
	}

	// (Required): Write the preview logic to be rendered in the EditHUDScreen.
	@Override
	public void preview(GuiGraphicsExtractor graphics) {
		String text = (ExampleHUDMod.DisplayText != null && !ExampleHUDMod.DisplayText.isEmpty()) ? ExampleHUDMod.DisplayText : "Preview Text";
		renderPanel(graphics, text);
	}

	private void renderPanel(GuiGraphicsExtractor guiGraphics, String text) {
		float rx = getRenderX(), ry = getRenderY();
		float sw = getScaledWidth(), sh = getScaledHeight();
		float fs = 14f * scale;
		if (ExampleHUDMod.ShowBackground) {
			int bg = ExampleHUDMod.BackgroundColor != null ? ExampleHUDMod.BackgroundColor.getRGB() : UIColors.withAlpha(UIColors.PURE_BLACK, 130);
			SkijaRenderer.rect(rx, ry, sw, sh, bg, 4f * scale);
		}
		int tc = ExampleHUDMod.TextColor != null ? ExampleHUDMod.TextColor.getRGB() : UIColors.PURE_WHITE;
		SkijaRenderer.text(text, rx + 8 * scale, ry + (sh - fs) / 2f, Fonts.PRETENDARD, tc, fs);
	}

}