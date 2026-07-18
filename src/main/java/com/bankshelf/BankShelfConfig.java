package com.bankshelf;

import java.awt.Color;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup(BankShelfConfig.GROUP)
public interface BankShelfConfig extends Config
{
	String GROUP = "bankshelf";

	@ConfigSection(
		name = "Panel",
		description = "Controls the bank quick-access panel.",
		position = 0
	)
	String panelSection = "panel";

	@ConfigSection(
		name = "Item variants",
		description = "Controls optional matching for potion doses, jewelry charges, and similar variants.",
		position = 1
	)
	String variantsSection = "variants";

	@ConfigItem(
		keyName = "showPanel",
		name = "Show panel",
		description = "Show the quick-access panel while the bank is open",
		position = 0,
		section = panelSection
	)
	default boolean showPanel()
	{
		return true;
	}

	@Range(
		min = 1,
		max = 16
	)
	@ConfigItem(
		keyName = "columns",
		name = "Slots X",
		description = "Number of visible item slots across the panel",
		position = 1,
		section = panelSection
	)
	default int columns()
	{
		return 5;
	}

	@Range(
		min = 1,
		max = 10
	)
	@ConfigItem(
		keyName = "rows",
		name = "Slots Y",
		description = "Number of visible item slots down the panel",
		position = 2,
		section = panelSection
	)
	default int rows()
	{
		return 5;
	}

	@ConfigItem(
		keyName = "panelTheme",
		name = "Panel theme",
		description = "Choose the game interface style used for the panel frame and separator",
		position = 3,
		section = panelSection
	)
	default PanelTheme panelTheme()
	{
		return PanelTheme.BANK;
	}

	@ConfigItem(
		keyName = "placementMode",
		name = "Occupied slot behavior",
		description = "Choose whether dropping onto an occupied slot swaps one item or inserts and shifts later items",
		position = 4,
		section = panelSection
	)
	default PlacementMode placementMode()
	{
		return PlacementMode.SWAP;
	}

	@Range(
		min = 0,
		max = 24
	)
	@ConfigItem(
		keyName = "slotSpacingX",
		name = "Slot spacing X",
		description = "Horizontal space between item slots",
		position = 5,
		section = panelSection
	)
	default int slotSpacingX()
	{
		return 5;
	}

	@Range(
		min = 0,
		max = 24
	)
	@ConfigItem(
		keyName = "slotSpacingY",
		name = "Slot spacing Y",
		description = "Vertical space between item slots",
		position = 6,
		section = panelSection
	)
	default int slotSpacingY()
	{
		return 5;
	}

	@Range(
		min = 0,
		max = 24
	)
	@ConfigItem(
		keyName = "contentPadding",
		name = "Content padding",
		description = "Visible space between the item grid and the inside of the panel frame",
		position = 7,
		section = panelSection
	)
	default int contentPadding()
	{
		return 5;
	}

	@Range(
		min = 0,
		max = 8
	)
	@ConfigItem(
		keyName = "slotPadding",
		name = "Slot padding",
		description = "Space around each native-size item sprite and click area",
		position = 8,
		section = panelSection
	)
	default int slotPadding()
	{
		return 2;
	}

	@Alpha
	@ConfigItem(
		keyName = "slotBackground",
		name = "Slot background",
		description = "Slot background RGBA color",
		position = 9,
		section = panelSection
	)
	default Color slotBackground()
	{
		return new Color(0x2E, 0x26, 0x1E, 0x42);
	}

	@Alpha
	@ConfigItem(
		keyName = "slotContour",
		name = "Slot contour",
		description = "Slot contour RGBA color",
		position = 10,
		section = panelSection
	)
	default Color slotContour()
	{
		return new Color(0x71, 0x64, 0x51, 0x0F);
	}

	@Alpha
	@ConfigItem(
		keyName = "slotHoverHighlight",
		name = "Slot hover highlight",
		description = "RGBA color shown over a slot while the cursor is hovering it",
		position = 11,
		section = panelSection
	)
	default Color slotHoverHighlight()
	{
		return new Color(0xC9, 0xA5, 0x63, 0x35);
	}

	@Alpha
	@ConfigItem(
		keyName = "slotDropHighlight",
		name = "Slot drop highlight",
		description = "RGBA color shown over a slot as an item drop target",
		position = 12,
		section = panelSection
	)
	default Color slotDropHighlight()
	{
		return new Color(0x71, 0xC3, 0xEA, 0x33);
	}

	@ConfigItem(
		keyName = "matchVariantsByDefault",
		name = "Match variants by default",
		description = "Make newly pinned items match related doses, charges, and variants by default",
		position = 0,
		section = variantsSection
	)
	default boolean matchVariantsByDefault()
	{
		return false;
	}

	@ConfigItem(
		keyName = "variantOrder",
		name = "Order",
		description = "Variant selected by a family slot when more than one is available",
		position = 1,
		section = variantsSection
	)
	default VariantOrder variantOrder()
	{
		return VariantOrder.LOWEST_CHARGES;
	}

	@ConfigItem(
		keyName = "panelData",
		name = "",
		description = "",
		hidden = true
	)
	default String panelData()
	{
		return "";
	}

	@ConfigItem(
		keyName = "activeSection",
		name = "",
		description = "",
		hidden = true
	)
	default int activeSection()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "panelOffsetInitialized",
		name = "",
		description = "",
		hidden = true
	)
	default boolean panelOffsetInitialized()
	{
		return false;
	}

	@ConfigItem(
		keyName = "panelOffsetX",
		name = "",
		description = "",
		hidden = true
	)
	default int panelOffsetX()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "panelOffsetY",
		name = "",
		description = "",
		hidden = true
	)
	default int panelOffsetY()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "panelLocationInitialized",
		name = "",
		description = "",
		hidden = true
	)
	default boolean panelLocationInitialized()
	{
		return false;
	}

	@ConfigItem(
		keyName = "panelLocationX",
		name = "",
		description = "",
		hidden = true
	)
	default int panelLocationX()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "panelLocationY",
		name = "",
		description = "",
		hidden = true
	)
	default int panelLocationY()
	{
		return 0;
	}
}
