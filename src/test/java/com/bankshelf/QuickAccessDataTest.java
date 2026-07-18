package com.bankshelf;

import java.util.Arrays;
import net.runelite.api.ScriptEvent;
import net.runelite.api.ScriptID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class QuickAccessDataTest
{
	@Test
	public void createsGeneralSectionByDefault()
	{
		QuickAccessData data = new QuickAccessData();
		data.normalize();

		assertEquals(1, data.sectionCount());
		assertEquals("General", data.getSection(0).name);
		assertEquals(
			SectionColor.ORANGE.getRgb(),
			data.getSection(0).titleColor);
	}

	@Test
	public void migratesLegacySectionsToTheDefaultTitleColor()
	{
		QuickAccessData data = new QuickAccessData();
		data.version = 3;
		QuickAccessData.Section section = new QuickAccessData.Section("Teleports");
		section.titleColor = 0;
		data.sections.add(section);

		data.normalize();

		assertEquals(
			SectionColor.ORANGE.getRgb(),
			data.getSection(0).titleColor);
		assertEquals(QuickAccessData.CURRENT_VERSION, data.version);
	}

	@Test
	public void migratesThePreviousDefaultTitleColorToOrange()
	{
		QuickAccessData data = new QuickAccessData();
		data.version = 5;
		QuickAccessData.Section section = new QuickAccessData.Section("Teleports");
		section.titleColor = 0xFFD88A;
		data.sections.add(section);

		data.normalize();

		assertEquals(SectionColor.ORANGE.getRgb(), data.getSection(0).titleColor);
		assertEquals(QuickAccessData.CURRENT_VERSION, data.version);
	}

	@Test
	public void storesAnIndependentTitleColorForEachSection()
	{
		QuickAccessData data = data();
		int potions = data.createSection("Potions");

		data.setSectionTitleColor(0, SectionColor.CYAN.getRgb());
		data.setSectionTitleColor(potions, SectionColor.PINK.getRgb());

		assertEquals(SectionColor.CYAN.getRgb(), data.getSection(0).titleColor);
		assertEquals(SectionColor.PINK.getRgb(), data.getSection(potions).titleColor);
	}

	@Test
	public void customSectionColorsPersistIncludingBlack()
	{
		QuickAccessData data = data();

		data.setSectionTitleColor(0, 0xFF123456);
		data.normalize();
		assertEquals(0x123456, data.getSection(0).titleColor);

		data.setSectionTitleColor(0, 0xFF000000);
		data.version = 5;
		data.normalize();
		assertEquals(0, data.getSection(0).titleColor);
	}

	@Test
	public void migratesTheLegacyDefaultSectionName()
	{
		QuickAccessData data = new QuickAccessData();
		data.version = 2;
		data.sections.add(new QuickAccessData.Section("Useful"));
		data.sections.add(new QuickAccessData.Section("Teleports"));

		data.normalize();

		assertEquals("General", data.getSection(0).name);
		assertEquals("Teleports", data.getSection(1).name);
		assertEquals(QuickAccessData.CURRENT_VERSION, data.version);
	}

	@Test
	public void placesItemAtExactEmptySlot()
	{
		QuickAccessData data = data();
		data.placeItem(0, 3, new QuickAccessData.PinnedItem(100, false));

		assertNull(data.getItem(0, 0));
		assertEquals(100, data.getItem(0, 3).itemId);
	}

	@Test
	public void insertModeShiftsItemsWithoutLosingThem()
	{
		QuickAccessData data = data();
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(100, false));
		data.placeItem(0, 1, new QuickAccessData.PinnedItem(200, false));
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(300, false), PlacementMode.INSERT);

		assertEquals(300, data.getItem(0, 0).itemId);
		assertEquals(100, data.getItem(0, 1).itemId);
		assertEquals(200, data.getItem(0, 2).itemId);
	}

	@Test
	public void swapModeDoesNotPushFollowingItems()
	{
		QuickAccessData data = data();
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(100, false));
		data.placeItem(0, 1, new QuickAccessData.PinnedItem(200, false));
		data.placeItem(0, 2, new QuickAccessData.PinnedItem(300, false));
		data.placeItem(0, 1, new QuickAccessData.PinnedItem(400, false), PlacementMode.SWAP);

		assertEquals(100, data.getItem(0, 0).itemId);
		assertEquals(400, data.getItem(0, 1).itemId);
		assertEquals(300, data.getItem(0, 2).itemId);
		assertEquals(200, data.getItem(0, 3).itemId);
	}

	@Test
	public void swapModeExchangesAnExistingPinWithItsTarget()
	{
		QuickAccessData data = data();
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(100, false));
		data.placeItem(0, 1, new QuickAccessData.PinnedItem(200, false));
		data.placeItem(0, 1, new QuickAccessData.PinnedItem(100, true), PlacementMode.SWAP);

		assertEquals(200, data.getItem(0, 0).itemId);
		assertEquals(100, data.getItem(0, 1).itemId);
		assertTrue(data.getItem(0, 1).matchVariations);
	}

	@Test
	public void internalSwapUsesTheSourceSlotForTheDisplacedItem()
	{
		QuickAccessData data = data();
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(100, false));
		data.placeItem(0, 1, new QuickAccessData.PinnedItem(200, false));

		data.moveItemWithin(0, 0, 1, PlacementMode.SWAP);

		assertEquals(200, data.getItem(0, 0).itemId);
		assertEquals(100, data.getItem(0, 1).itemId);
	}

	@Test
	public void internalInsertMovesTheIntervalWithoutCreatingDuplicates()
	{
		QuickAccessData data = data();
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(100, false));
		data.placeItem(0, 1, new QuickAccessData.PinnedItem(200, false));
		data.placeItem(0, 2, new QuickAccessData.PinnedItem(300, false));

		data.moveItemWithin(0, 0, 2, PlacementMode.INSERT);

		assertEquals(200, data.getItem(0, 0).itemId);
		assertEquals(300, data.getItem(0, 1).itemId);
		assertEquals(100, data.getItem(0, 2).itemId);
	}

	@Test
	public void visibleInsertMovesDirectlyToAnEmptyTarget()
	{
		QuickAccessData data = data();
		int nextRow = QuickAccessData.GRID_COLUMNS;
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(100, false));
		data.placeItem(0, 1, new QuickAccessData.PinnedItem(200, false));

		boolean moved = data.moveItemWithinSlots(
			0,
			0,
			nextRow,
			PlacementMode.INSERT,
			Arrays.asList(0, 1, nextRow, nextRow + 1));

		assertTrue(moved);
		assertNull(data.getItem(0, 0));
		assertEquals(200, data.getItem(0, 1).itemId);
		assertEquals(100, data.getItem(0, nextRow).itemId);
	}

	@Test
	public void visibleInternalInsertDoesNotTouchHiddenColumns()
	{
		QuickAccessData data = data();
		int nextRow = QuickAccessData.GRID_COLUMNS;
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(100, false));
		data.placeItem(0, 1, new QuickAccessData.PinnedItem(200, false));
		data.placeItem(0, 2, new QuickAccessData.PinnedItem(900, false));
		data.placeItem(0, nextRow, new QuickAccessData.PinnedItem(300, false));
		data.placeItem(0, nextRow + 1, new QuickAccessData.PinnedItem(400, false));

		boolean moved = data.moveItemWithinSlots(
			0,
			0,
			nextRow,
			PlacementMode.INSERT,
			Arrays.asList(0, 1, nextRow, nextRow + 1));

		assertTrue(moved);
		assertEquals(200, data.getItem(0, 0).itemId);
		assertEquals(300, data.getItem(0, 1).itemId);
		assertEquals(900, data.getItem(0, 2).itemId);
		assertEquals(100, data.getItem(0, nextRow).itemId);
		assertEquals(400, data.getItem(0, nextRow + 1).itemId);
	}

	@Test
	public void visibleBankInsertStopsAtTheFirstVisibleEmptySlot()
	{
		QuickAccessData data = data();
		int nextRow = QuickAccessData.GRID_COLUMNS;
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(100, false));
		data.placeItem(0, 1, new QuickAccessData.PinnedItem(200, false));
		data.placeItem(0, 2, new QuickAccessData.PinnedItem(900, false));
		data.placeItem(0, nextRow, new QuickAccessData.PinnedItem(300, false));

		boolean placed = data.placeItemWithinSlots(
			0,
			1,
			new QuickAccessData.PinnedItem(400, false),
			PlacementMode.INSERT,
			Arrays.asList(0, 1, nextRow, nextRow + 1));

		assertTrue(placed);
		assertEquals(100, data.getItem(0, 0).itemId);
		assertEquals(400, data.getItem(0, 1).itemId);
		assertEquals(900, data.getItem(0, 2).itemId);
		assertEquals(200, data.getItem(0, nextRow).itemId);
		assertEquals(300, data.getItem(0, nextRow + 1).itemId);
	}

	@Test
	public void visibleBankInsertRejectsAFullGridWithoutOverflow()
	{
		QuickAccessData data = data();
		int nextRow = QuickAccessData.GRID_COLUMNS;
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(100, false));
		data.placeItem(0, 1, new QuickAccessData.PinnedItem(200, false));
		data.placeItem(0, nextRow, new QuickAccessData.PinnedItem(300, false));
		data.placeItem(0, nextRow + 1, new QuickAccessData.PinnedItem(400, false));

		boolean placed = data.placeItemWithinSlots(
			0,
			1,
			new QuickAccessData.PinnedItem(500, false),
			PlacementMode.INSERT,
			Arrays.asList(0, 1, nextRow, nextRow + 1));

		assertFalse(placed);
		assertEquals(100, data.getItem(0, 0).itemId);
		assertEquals(200, data.getItem(0, 1).itemId);
		assertNull(data.getItem(0, 2));
		assertEquals(300, data.getItem(0, nextRow).itemId);
		assertEquals(400, data.getItem(0, nextRow + 1).itemId);
		assertNull(data.getItem(0, nextRow + 2));
	}

	@Test
	public void migratesLegacyRowsIntoAbsoluteGrid()
	{
		QuickAccessData data = new QuickAccessData();
		data.version = 1;
		data.sections.add(new QuickAccessData.Section("Useful"));
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(100, false));
		data.placeItem(0, 4, new QuickAccessData.PinnedItem(200, false));
		data.placeItem(0, 7, new QuickAccessData.PinnedItem(300, false));

		data.normalize(4);

		assertEquals(100, data.getItem(0, 0).itemId);
		assertEquals(200, data.getItem(0, QuickAccessData.GRID_COLUMNS).itemId);
		assertEquals(300, data.getItem(0, QuickAccessData.GRID_COLUMNS + 3).itemId);
		assertEquals(QuickAccessData.CURRENT_VERSION, data.version);
	}

	@Test
	public void migratesTheTenColumnAbsoluteGridToSixteenColumns()
	{
		QuickAccessData data = new QuickAccessData();
		data.version = 6;
		data.sections.add(new QuickAccessData.Section("General"));
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(100, false));
		data.placeItem(0, 9, new QuickAccessData.PinnedItem(200, false));
		data.placeItem(0, 10, new QuickAccessData.PinnedItem(300, false));
		data.placeItem(0, 19, new QuickAccessData.PinnedItem(400, false));
		data.placeItem(0, 20, new QuickAccessData.PinnedItem(500, false));

		data.normalize(5);

		assertEquals(100, data.getItem(0, 0).itemId);
		assertEquals(200, data.getItem(0, 9).itemId);
		assertNull(data.getItem(0, 10));
		assertEquals(300, data.getItem(0, 16).itemId);
		assertEquals(400, data.getItem(0, 25).itemId);
		assertEquals(500, data.getItem(0, 32).itemId);
		assertEquals(QuickAccessData.CURRENT_VERSION, data.version);
	}

	@Test
	public void duplicateDropMovesExistingPin()
	{
		QuickAccessData data = data();
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(100, false));
		data.placeItem(0, 3, new QuickAccessData.PinnedItem(100, true));

		assertNull(data.getItem(0, 0));
		assertEquals(100, data.getItem(0, 3).itemId);
		assertTrue(data.getItem(0, 3).matchVariations);
	}

	@Test
	public void overflowCreatesAdditionalPages()
	{
		QuickAccessData data = data();
		data.placeItem(
			0,
			QuickAccessData.GRID_COLUMNS * 2,
			new QuickAccessData.PinnedItem(100, false));

		assertEquals(2, data.pageCount(0, 2));
	}

	@Test
	public void visibleColumnChangesDoNotChangeAbsoluteCoordinates()
	{
		assertEquals(
			QuickAccessData.GRID_COLUMNS + 3,
			QuickAccessData.visibleSlotToAbsolute(7, 0, 2, 4));
		assertEquals(
			QuickAccessData.GRID_COLUMNS + 3,
			QuickAccessData.visibleSlotToAbsolute(9, 0, 2, 6));
	}

	@Test
	public void bankPlaceholdersCanBePinnedAsMissingReferences()
	{
		assertTrue(BankShelfPlugin.isPinnableBankItem(100));
		assertFalse(BankShelfPlugin.isPinnableBankItem(ItemID.BANK_FILLER));
		assertEquals(100, BankShelfPlugin.canonicalBankPinItemId(200, 1, 100));
		assertEquals(100, BankShelfPlugin.canonicalBankPinItemId(100, -1, 200));
	}

	@Test
	public void bankDragScrollListenerCanBeRestoredAfterPanelDropSuppression()
	{
		assertArrayEquals(
			new Object[]{
				ScriptID.BANKMAIN_DRAGSCROLL,
				ScriptEvent.WIDGET_ID,
				ScriptEvent.WIDGET_INDEX,
				ScriptEvent.MOUSE_X,
				ScriptEvent.MOUSE_Y,
				InterfaceID.Bankmain.SCROLLBAR,
				0
			},
			BankShelfPlugin.bankDragScrollListener());
	}

	@Test
	public void movingItemUsesFirstEmptyTargetSlot()
	{
		QuickAccessData data = data();
		int second = data.createSection("Potions");
		data.placeItem(0, 1, new QuickAccessData.PinnedItem(100, false));
		data.placeItem(second, 0, new QuickAccessData.PinnedItem(200, false));

		data.moveItem(0, 1, second);

		assertNull(data.getItem(0, 1));
		assertEquals(200, data.getItem(second, 0).itemId);
		assertEquals(100, data.getItem(second, 1).itemId);
	}

	@Test
	public void deletingOnlySectionClearsIt()
	{
		QuickAccessData data = data();
		data.placeItem(0, 0, new QuickAccessData.PinnedItem(100, false));

		data.deleteSection(0);

		assertEquals(1, data.sectionCount());
		assertTrue(data.isSectionEmpty(0));
		assertFalse(data.getSection(0).name.isEmpty());
	}

	private QuickAccessData data()
	{
		QuickAccessData data = new QuickAccessData();
		data.normalize();
		return data;
	}
}
