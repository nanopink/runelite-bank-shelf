package com.bankshelf;

import java.awt.Color;
import net.runelite.api.gameval.SpriteID;

public enum PanelTheme
{
	BANK(
		"Bank",
		SpriteID.Steelborder2.EDGE_TOP,
		SpriteID.Miscgraphics.IRON_RIVETS_VERTICAL,
		SpriteID.Miscgraphics.IRON_RIVETS_HORIZONTAL,
		SpriteID.Steelborder2.EDGE_RIGHT,
		SpriteID.Steelborder.TOP_LEFT,
		SpriteID.Steelborder.TOP_RIGHT,
		SpriteID.Steelborder.BOTTOM_LEFT,
		SpriteID.Steelborder.BOTTOM_RIGHT,
		-1,
		new Color(0x2E, 0x2B, 0x23),
		6,
		1),
	INVENTORY(
		"Inventory",
		SpriteID.V2StoneBorders.SIDE_PANEL_EDGE_TOP,
		SpriteID.V2StoneBorders.SIDE_PANEL_EDGE_LEFT,
		SpriteID.V2StoneBorders.SIDE_PANEL_EDGE_BOTTOM,
		SpriteID.V2StoneBorders.SIDE_PANEL_EDGE_RIGHT,
		SpriteID.V2StoneBorders.SIDE_PANEL_CORNER_TOP_LEFT,
		SpriteID.V2StoneBorders.SIDE_PANEL_CORNER_TOP_RIGHT,
		SpriteID.V2StoneBorders.SIDE_PANEL_CORNER_BOTTOM_LEFT,
		SpriteID.V2StoneBorders.SIDE_PANEL_CORNER_BOTTOM_RIGHT,
		SpriteID.V2StoneBorders.SIDE_PANEL_EDGE_HORIZONTAL,
		null,
		7,
		5);

	private final String displayName;
	final int topSpriteId;
	final int leftSpriteId;
	final int bottomSpriteId;
	final int rightSpriteId;
	final int topLeftSpriteId;
	final int topRightSpriteId;
	final int bottomLeftSpriteId;
	final int bottomRightSpriteId;
	final int separatorSpriteId;
	final Color separatorColor;
	final int borderSize;
	final int separatorSize;

	PanelTheme(
		String displayName,
		int topSpriteId,
		int leftSpriteId,
		int bottomSpriteId,
		int rightSpriteId,
		int topLeftSpriteId,
		int topRightSpriteId,
		int bottomLeftSpriteId,
		int bottomRightSpriteId,
		int separatorSpriteId,
		Color separatorColor,
		int borderSize,
		int separatorSize)
	{
		this.displayName = displayName;
		this.topSpriteId = topSpriteId;
		this.leftSpriteId = leftSpriteId;
		this.bottomSpriteId = bottomSpriteId;
		this.rightSpriteId = rightSpriteId;
		this.topLeftSpriteId = topLeftSpriteId;
		this.topRightSpriteId = topRightSpriteId;
		this.bottomLeftSpriteId = bottomLeftSpriteId;
		this.bottomRightSpriteId = bottomRightSpriteId;
		this.separatorSpriteId = separatorSpriteId;
		this.separatorColor = separatorColor;
		this.borderSize = borderSize;
		this.separatorSize = separatorSize;
	}

	@Override
	public String toString()
	{
		return displayName;
	}
}
