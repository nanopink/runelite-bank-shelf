package com.bankshelf;

import java.awt.Color;

enum SectionColor
{
	WHITE("White", 0xFFFFFF),
	RED("Red", 0xFF6666),
	ORANGE("Orange", 0xFF981F),
	YELLOW("Yellow", 0xFFFF66),
	GREEN("Green", 0x80E878),
	CYAN("Cyan", 0x66E6E6),
	BLUE("Blue", 0x7CA8FF),
	PURPLE("Purple", 0xC58AFF),
	PINK("Pink", 0xFF8EC7);

	private final String displayName;
	private final int rgb;

	SectionColor(String displayName, int rgb)
	{
		this.displayName = displayName;
		this.rgb = rgb;
	}

	String getDisplayName()
	{
		return displayName;
	}

	int getRgb()
	{
		return rgb;
	}

	Color getColor()
	{
		return new Color(rgb);
	}

	static int normalizeRgb(int rgb)
	{
		return rgb & 0xFFFFFF;
	}
}
