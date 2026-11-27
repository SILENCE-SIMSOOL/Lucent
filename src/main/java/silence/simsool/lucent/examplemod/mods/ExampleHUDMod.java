package silence.simsool.lucent.examplemod.mods;

import java.awt.Color;

import silence.simsool.lucent.Lucent;
import silence.simsool.lucent.general.enums.ConfigType;
import silence.simsool.lucent.general.models.abstracts.Mod;
import silence.simsool.lucent.general.models.interfaces.annotations.ModConfig;

public class ExampleHUDMod extends Mod {

	public ExampleHUDMod() {
		super(
				"Example HUD Mod",
				"Displays a customizable example HUD overlay.",
				"HUD",
				"hud, example, overlay",
				"\uE660",
				false,
				true
		);
	}

	public static boolean isEnabled() {
		return Lucent.config.isModuleEnabled(ExampleHUDMod.class);
	}

	@ModConfig(
		type = ConfigType.SWITCH,
		name = "Show Background",
		description = "Toggle the background box behind the example HUD.",
		category = "General",
		priority = 400
	)
	public static boolean ShowBackground = true;

	@ModConfig(
		type = ConfigType.COLOR,
		name = "Background Color",
		description = "Background color of the example HUD.",
		category = "General",
		priority = 300
	)
	public static Color BackgroundColor = new Color(0, 0, 0, 130);

	@ModConfig(
		type = ConfigType.COLOR,
		name = "Text Color",
		description = "Text color of the example HUD.",
		category = "General",
		priority = 200
	)
	public static Color TextColor = new Color(255, 255, 255, 255);

	@ModConfig(
		type = ConfigType.TEXT,
		name = "Display Text",
		description = "Text displayed in the example HUD.",
		category = "General",
		priority = 100
	)
	public static String DisplayText = "Hello World";
}