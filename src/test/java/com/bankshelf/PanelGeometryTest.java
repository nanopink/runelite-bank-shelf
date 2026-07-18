package com.bankshelf;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PanelGeometryTest
{
	private static final int SPACING_X = 5;
	private static final int SPACING_Y = 5;
	private static final int CELL_PADDING = 2;
	private static final int CONTENT_PADDING = 5;

	@Test
	public void defaultSlotColorsUseArgbValuesFromTheSettingsDesign()
	{
		BankShelfConfig config = new BankShelfConfig()
		{
		};

		assertEquals("bankshelf", BankShelfConfig.GROUP);
		assertEquals(new Color(0x2E, 0x26, 0x1E, 0x42), config.slotBackground());
		assertEquals(new Color(0x71, 0x64, 0x51, 0x0F), config.slotContour());
		assertEquals(new Color(0xC9, 0xA5, 0x63, 0x35), config.slotHoverHighlight());
		assertEquals(new Color(0x71, 0xC3, 0xEA, 0x33), config.slotDropHighlight());
		assertEquals(PanelTheme.BANK, config.panelTheme());
		assertEquals(5, config.columns());
		assertEquals(5, config.rows());
	}

	@Test
	public void panelThemesUseTheirNativeFrameGeometry()
	{
		assertEquals("Bank", PanelTheme.BANK.toString());
		assertEquals(6, PanelTheme.BANK.borderSize);
		assertEquals(1, PanelTheme.BANK.separatorSize);
		assertEquals(new Color(0x2E, 0x2B, 0x23), PanelTheme.BANK.separatorColor);
		assertEquals("Inventory", PanelTheme.INVENTORY.toString());
		assertEquals(7, PanelTheme.INVENTORY.borderSize);
		assertEquals(5, PanelTheme.INVENTORY.separatorSize);
	}

	@Test
	public void headerContentIsCenteredBetweenTheTopFrameAndSeparator()
	{
		PanelGeometry geometry = PanelGeometry.create(
			5,
			5,
			SPACING_X,
			SPACING_Y,
			CELL_PADDING,
			CONTENT_PADDING);

		assertEquals(9, geometry.previousSection.y);
		assertEquals(geometry.previousSection.y, geometry.nextSection.y);
		assertEquals(geometry.previousSection.y, geometry.addSection.y);
		assertEquals(7, geometry.titleText.y);
		assertEquals(29, geometry.titleText.height);
		assertEquals(0, geometry.title.y);
		assertEquals(geometry.header.height, geometry.title.height);
	}

	@Test
	public void expandedGridSupportsSixteenByTenVisibleSlots()
	{
		PanelGeometry geometry = PanelGeometry.create(
			16,
			10,
			SPACING_X,
			SPACING_Y,
			CELL_PADDING,
			CONTENT_PADDING);

		assertEquals(160, geometry.cells.size());
		assertEquals(160, geometry.slots.size());
	}

	@Test
	public void pendingMoveTransparencyIsPublishedWithoutMutatingTheOldView()
	{
		PanelView original = PanelView.initial();
		PanelView pending = original.withPendingMoveSource(4);

		assertEquals(-1, original.pendingMoveSourceSlot);
		assertEquals(4, pending.pendingMoveSourceSlot);
		assertEquals(original.geometry, pending.geometry);
		assertEquals(original.items, pending.items);
	}

	@Test
	public void defaultSlotsUseNativeBankItemDimensions()
	{
		PanelGeometry geometry = PanelGeometry.create(
			4,
			2,
			SPACING_X,
			SPACING_Y,
			CELL_PADDING,
			CONTENT_PADDING);
		Rectangle first = geometry.slots.get(0);
		Rectangle second = geometry.slots.get(1);
		Rectangle nextRow = geometry.slots.get(4);
		Rectangle firstCell = geometry.cells.get(0);
		Rectangle secondCell = geometry.cells.get(1);
		Rectangle nextRowCell = geometry.cells.get(4);

		assertEquals(36, first.width);
		assertEquals(32, first.height);
		assertEquals(40, firstCell.width);
		assertEquals(36, firstCell.height);
		assertEquals(SPACING_X, secondCell.x - firstCell.x - firstCell.width);
		assertEquals(SPACING_Y, nextRowCell.y - firstCell.y - firstCell.height);
		assertEquals(SPACING_X + CELL_PADDING * 2, second.x - first.x - first.width);
		assertEquals(SPACING_Y + CELL_PADDING * 2, nextRow.y - first.y - first.height);
	}

	@Test
	public void layoutAlwaysUsesItsNaturalSize()
	{
		Dimension base = PanelGeometry.defaultSize(
			4,
			2,
			SPACING_X,
			SPACING_Y,
			CELL_PADDING,
			CONTENT_PADDING);
		PanelGeometry geometry = PanelGeometry.create(
			4,
			2,
			SPACING_X,
			SPACING_Y,
			CELL_PADDING,
			CONTENT_PADDING);
		assertEquals(base, geometry.size);
		assertEquals(new Rectangle(geometry.slots.get(0)), geometry.slots.get(0));
	}

	@Test
	public void spacingAndPaddingChangeThePanelFootprint()
	{
		Dimension compact = PanelGeometry.defaultSize(4, 2, 0, 0, 0, 0);
		Dimension roomy = PanelGeometry.defaultSize(4, 2, 16, 10, 8, 12);

		assertTrue(roomy.width > compact.width);
		assertTrue(roomy.height > compact.height);
	}

	@Test
	public void contentPaddingMeasuresTheVisibleGapInsideTheFrame()
	{
		PanelGeometry geometry = PanelGeometry.create(
			4,
			2,
			5,
			5,
			CELL_PADDING,
			CONTENT_PADDING);
		int rightOuterGap = geometry.size.width - geometry.grid.x - geometry.grid.width;
		int bottomOuterGap = geometry.size.height - geometry.grid.y - geometry.grid.height;

		assertEquals(2, PanelGeometry.contentTopInset());
		assertEquals(
			CONTENT_PADDING,
			geometry.grid.y - geometry.header.height - PanelGeometry.contentTopInset());
		assertEquals(CONTENT_PADDING, geometry.grid.x - PanelGeometry.contentFrameInset());
		assertEquals(CONTENT_PADDING, rightOuterGap - PanelGeometry.contentFrameInset());
		assertEquals(CONTENT_PADDING, bottomOuterGap - PanelGeometry.contentFrameInset());
	}

	@Test
	public void boundaryClampingDoesNotAccumulateHiddenDragDistance()
	{
		Rectangle permitted = new Rectangle(25, 40, 800, 600);
		Rectangle atLeftEdge = new Rectangle(25, 100, 200, 120);

		Point clamped = PanelGeometry.clampPanelLocation(atLeftEdge, -500, 0, permitted);
		assertEquals(new Point(25, 100), clamped);

		Rectangle stillAtLeftEdge = new Rectangle(clamped.x, clamped.y, 200, 120);
		Point movedBack = PanelGeometry.clampPanelLocation(stillAtLeftEdge, 4, 0, permitted);
		assertEquals(new Point(29, 100), movedBack);
	}

	@Test
	public void temporaryBoundaryShrinkDoesNotChangeTheRequestedLocation()
	{
		Point requested = new Point(700, 100);
		Rectangle panel = new Rectangle(requested.x, requested.y, 200, 120);
		Rectangle temporarilyNarrow = new Rectangle(0, 0, 760, 600);
		Rectangle restored = new Rectangle(0, 0, 1000, 600);

		assertEquals(
			new Point(560, 100),
			PanelGeometry.clampPanelLocation(panel, 0, 0, temporarilyNarrow));
		assertEquals(new Point(700, 100), requested);
		assertEquals(
			requested,
			PanelGeometry.clampPanelLocation(panel, 0, 0, restored));
	}

	@Test
	public void dragLocationTracksThePointerInsteadOfRenderedFrameDeltas()
	{
		Rectangle staleRenderedPanel = new Rectangle(100, 100, 200, 120);
		Rectangle permitted = new Rectangle(0, 0, 800, 600);
		Point grabOffset = new Point(20, 10);

		assertEquals(
			new Point(300, 240),
			PanelGeometry.dragLocation(
				staleRenderedPanel,
				new Point(320, 250),
				grabOffset,
				permitted));
	}

	@Test
	public void boundaryClampingPreservesTheOriginalGrabPoint()
	{
		Rectangle panel = new Rectangle(100, 100, 200, 120);
		Rectangle permitted = new Rectangle(0, 0, 800, 600);
		Point grabOffset = new Point(20, 10);

		assertEquals(
			new Point(600, 100),
			PanelGeometry.dragLocation(
				panel,
				new Point(900, 110),
				grabOffset,
				permitted));
		assertEquals(
			new Point(600, 100),
			PanelGeometry.dragLocation(
				panel,
				new Point(620, 110),
				grabOffset,
				permitted));
		assertEquals(
			new Point(599, 100),
			PanelGeometry.dragLocation(
				panel,
				new Point(619, 110),
				grabOffset,
				permitted));
	}

	@Test
	public void oversizedPanelsAnchorToThePermittedParentOrigin()
	{
		Rectangle permitted = new Rectangle(25, 40, 100, 80);
		Rectangle panel = new Rectangle(500, 500, 200, 120);

		assertEquals(
			new Point(25, 40),
			PanelGeometry.clampPanelLocation(panel, 0, 0, permitted));
	}

	@Test
	public void legacyBankOffsetCanBeMigratedToOneAbsoluteLocation()
	{
		Rectangle originalBank = new Rectangle(100, 80, 488, 331);
		Point offset = new Point(510, 30);
		Point migratedLocation = PanelGeometry.locationFromAnchor(originalBank, offset);

		assertEquals(new Point(610, 110), migratedLocation);
	}

	@Test
	public void visualAndInteractiveSlotBoundsUseTheSameParentClip()
	{
		Rectangle permitted = new Rectangle(50, 50, 100, 100);
		Rectangle nativeSlot = new Rectangle(130, 70, 36, 32);

		assertEquals(
			new Rectangle(130, 70, 20, 32),
			PanelGeometry.clipToPermittedBounds(nativeSlot, permitted));
	}

	@Test
	public void cellPaddingExpandsTheVisualBackgroundAroundTheNativeSlot()
	{
		Rectangle nativeSlot = new Rectangle(100, 80, 36, 32);
		Rectangle visualCell = PanelGeometry.visualCellBounds(nativeSlot, 2);

		assertEquals(new Rectangle(98, 78, 40, 36), visualCell);
		assertEquals(new Rectangle(100, 80, 36, 32), nativeSlot);
	}

	@Test
	public void cellPaddingIncreasesThePanelWithoutIncreasingNativeHitboxes()
	{
		PanelGeometry compact = PanelGeometry.create(4, 2, 5, 5, 0, 5);
		PanelGeometry padded = PanelGeometry.create(4, 2, 5, 5, 2, 5);

		assertEquals(compact.size.width + 16, padded.size.width);
		assertEquals(compact.size.height + 8, padded.size.height);
		assertEquals(new Dimension(36, 32), compact.slots.get(0).getSize());
		assertEquals(new Dimension(36, 32), padded.slots.get(0).getSize());
	}
}
