package com.bankshelf;

import java.awt.Color;
import java.awt.image.BufferedImage;

final class BankPanelAssets
{
	final BufferedImage texture;
	final Color surfaceColor;
	final float surfaceOpacity;
	final boolean textureTiling;
	final BufferedImage top;
	final BufferedImage left;
	final BufferedImage bottom;
	final BufferedImage right;
	final BufferedImage topLeft;
	final BufferedImage topRight;
	final BufferedImage bottomLeft;
	final BufferedImage bottomRight;
	final BufferedImage separator;
	final Color separatorColor;
	final int borderSize;
	final int separatorSize;

	BankPanelAssets(
		BufferedImage texture,
		Color surfaceColor,
		float surfaceOpacity,
		boolean textureTiling,
		BufferedImage top,
		BufferedImage left,
		BufferedImage bottom,
		BufferedImage right,
		BufferedImage topLeft,
		BufferedImage topRight,
		BufferedImage bottomLeft,
		BufferedImage bottomRight,
		BufferedImage separator,
		Color separatorColor,
		int borderSize,
		int separatorSize)
	{
		this.texture = texture;
		this.surfaceColor = surfaceColor;
		this.surfaceOpacity = surfaceOpacity;
		this.textureTiling = textureTiling;
		this.top = top;
		this.left = left;
		this.bottom = bottom;
		this.right = right;
		this.topLeft = topLeft;
		this.topRight = topRight;
		this.bottomLeft = bottomLeft;
		this.bottomRight = bottomRight;
		this.separator = separator;
		this.separatorColor = separatorColor;
		this.borderSize = Math.max(1, borderSize);
		this.separatorSize = Math.max(1, separatorSize);
	}

	static BankPanelAssets empty()
	{
		return new BankPanelAssets(
			null,
			null,
			1f,
			true,
			null,
			null,
			null,
			null,
			null,
			null,
			null,
			null,
			null,
			null,
			7,
			5);
	}

	boolean hasSurface()
	{
		return texture != null || surfaceColor != null;
	}

	boolean isComplete()
	{
		return hasSurface()
			&& top != null
			&& left != null
			&& bottom != null
			&& right != null
			&& topLeft != null
			&& topRight != null
			&& bottomLeft != null
			&& bottomRight != null
			&& (separator != null || separatorColor != null);
	}
}
