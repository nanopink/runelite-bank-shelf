package com.bankshelf;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class PanelGeometry
{
	private static final int HEADER_HEIGHT = 38;
	private static final int HEADER_PADDING = 10;
	private static final int CONTROL_SIZE = 24;
	private static final int CONTROL_GAP = 4;
	private static final int HEADER_TOP_FRAME_INSET = 7;
	private static final int HEADER_SEPARATOR_OVERLAP = 2;
	private static final int SLOT_WIDTH = 36;
	private static final int SLOT_HEIGHT = 32;
	private static final int MINIMUM_HEADER_WIDTH = 128;
	private static final int CONTENT_FRAME_INSET = 6;
	private static final int CONTENT_TOP_INSET = 2;

	final Dimension size;
	final Rectangle header;
	final Rectangle title;
	final Rectangle titleText;
	final Rectangle previousSection;
	final Rectangle nextSection;
	final Rectangle addSection;
	final Rectangle grid;
	final List<Rectangle> cells;
	final List<Rectangle> slots;

	private PanelGeometry(
		Dimension size,
		Rectangle header,
		Rectangle title,
		Rectangle titleText,
		Rectangle previousSection,
		Rectangle nextSection,
		Rectangle addSection,
		Rectangle grid,
		List<Rectangle> cells,
		List<Rectangle> slots)
	{
		this.size = size;
		this.header = header;
		this.title = title;
		this.titleText = titleText;
		this.previousSection = previousSection;
		this.nextSection = nextSection;
		this.addSection = addSection;
		this.grid = grid;
		this.cells = Collections.unmodifiableList(cells);
		this.slots = Collections.unmodifiableList(slots);
	}

	static Dimension defaultSize(
		int columns,
		int rows,
		int horizontalGap,
		int verticalGap,
		int cellPadding,
		int contentPadding)
	{
		int safeColumns = Math.max(1, columns);
		int safeRows = Math.max(1, rows);
		int safeHorizontalGap = Math.max(0, horizontalGap);
		int safeVerticalGap = Math.max(0, verticalGap);
		int safeCellPadding = Math.max(0, cellPadding);
		int safePadding = Math.max(0, contentPadding);
		int cellWidth = SLOT_WIDTH + safeCellPadding * 2;
		int cellHeight = SLOT_HEIGHT + safeCellPadding * 2;
		int gridWidth = safeColumns * cellWidth + (safeColumns - 1) * safeHorizontalGap;
		int gridHeight = safeRows * cellHeight + (safeRows - 1) * safeVerticalGap;
		int framedPadding = safePadding + CONTENT_FRAME_INSET;
		int width = Math.max(MINIMUM_HEADER_WIDTH, gridWidth + framedPadding * 2);
		int height = HEADER_HEIGHT
			+ CONTENT_TOP_INSET
			+ safePadding
			+ gridHeight
			+ framedPadding;
		return new Dimension(width, height);
	}

	static Point clampPanelLocation(
		Rectangle currentBounds,
		int deltaX,
		int deltaY,
		Rectangle permittedBounds)
	{
		int minX = permittedBounds.x;
		int minY = permittedBounds.y;
		int maxX = Math.max(minX, permittedBounds.x + permittedBounds.width - currentBounds.width);
		int maxY = Math.max(minY, permittedBounds.y + permittedBounds.height - currentBounds.height);
		return new Point(
			Math.max(minX, Math.min(maxX, currentBounds.x + deltaX)),
			Math.max(minY, Math.min(maxY, currentBounds.y + deltaY)));
	}

	static Point dragLocation(
		Rectangle panelBounds,
		Point pointer,
		Point dragOffset,
		Rectangle permittedBounds)
	{
		Rectangle requestedBounds = new Rectangle(
			pointer.x - dragOffset.x,
			pointer.y - dragOffset.y,
			panelBounds.width,
			panelBounds.height);
		return clampPanelLocation(requestedBounds, 0, 0, permittedBounds);
	}

	static Point locationFromAnchor(Rectangle anchorBounds, Point offset)
	{
		return new Point(anchorBounds.x + offset.x, anchorBounds.y + offset.y);
	}

	static int contentFrameInset()
	{
		return CONTENT_FRAME_INSET;
	}

	static int contentTopInset()
	{
		return CONTENT_TOP_INSET;
	}

	static Rectangle clipToPermittedBounds(Rectangle bounds, Rectangle permittedBounds)
	{
		Rectangle intersection = bounds.intersection(permittedBounds);
		return intersection.isEmpty() ? new Rectangle() : intersection;
	}

	static Rectangle visualCellBounds(Rectangle nativeSlot, int padding)
	{
		int safePadding = Math.max(0, padding);
		return new Rectangle(
			nativeSlot.x - safePadding,
			nativeSlot.y - safePadding,
			nativeSlot.width + safePadding * 2,
			nativeSlot.height + safePadding * 2);
	}

	static PanelGeometry create(
		int columns,
		int rows,
		int horizontalGap,
		int verticalGap,
		int cellPadding,
		int contentPadding)
	{
		int safeColumns = Math.max(1, columns);
		int safeRows = Math.max(1, rows);
		int safeHorizontalGap = Math.max(0, horizontalGap);
		int safeVerticalGap = Math.max(0, verticalGap);
		int safeCellPadding = Math.max(0, cellPadding);
		int safePadding = Math.max(0, contentPadding);
		Dimension size = defaultSize(
			safeColumns,
			safeRows,
			safeHorizontalGap,
			safeVerticalGap,
			safeCellPadding,
			safePadding);

		Rectangle header = new Rectangle(0, 0, size.width, HEADER_HEIGHT);
		int headerContentHeight = HEADER_HEIGHT
			- HEADER_TOP_FRAME_INSET
			- HEADER_SEPARATOR_OVERLAP;
		int controlY = HEADER_TOP_FRAME_INSET + (headerContentHeight - CONTROL_SIZE) / 2;
		Rectangle previous = new Rectangle(HEADER_PADDING, controlY, CONTROL_SIZE, CONTROL_SIZE);
		Rectangle add = new Rectangle(
			size.width - HEADER_PADDING - CONTROL_SIZE,
			controlY,
			CONTROL_SIZE,
			CONTROL_SIZE);
		Rectangle next = new Rectangle(
			add.x - CONTROL_GAP - CONTROL_SIZE,
			controlY,
			CONTROL_SIZE,
			CONTROL_SIZE);
		int titleX = previous.x + previous.width + CONTROL_GAP;
		Rectangle title = new Rectangle(
			titleX,
			0,
			Math.max(1, next.x - CONTROL_GAP - titleX),
			HEADER_HEIGHT);
		Rectangle titleText = new Rectangle(
			title.x,
			HEADER_TOP_FRAME_INSET,
			title.width,
			headerContentHeight);

		int cellWidth = SLOT_WIDTH + safeCellPadding * 2;
		int cellHeight = SLOT_HEIGHT + safeCellPadding * 2;
		int gridWidth = safeColumns * cellWidth + (safeColumns - 1) * safeHorizontalGap;
		int gridHeight = safeRows * cellHeight + (safeRows - 1) * safeVerticalGap;
		int gridX = (size.width - gridWidth) / 2;
		int gridY = HEADER_HEIGHT + CONTENT_TOP_INSET + safePadding;
		Rectangle grid = new Rectangle(gridX, gridY, gridWidth, gridHeight);
		List<Rectangle> cells = new ArrayList<>(safeColumns * safeRows);
		List<Rectangle> slots = buildSlots(
			grid,
			safeColumns,
			safeRows,
			safeHorizontalGap,
			safeVerticalGap,
			safeCellPadding,
			cells);
		return new PanelGeometry(
			size,
			header,
			title,
			titleText,
			previous,
			next,
			add,
			grid,
			cells,
			slots);
	}

	private static List<Rectangle> buildSlots(
		Rectangle grid,
		int columns,
		int rows,
		int horizontalGap,
		int verticalGap,
		int cellPadding,
		List<Rectangle> cells)
	{
		List<Rectangle> slots = new ArrayList<>(columns * rows);
		int cellWidth = SLOT_WIDTH + cellPadding * 2;
		int cellHeight = SLOT_HEIGHT + cellPadding * 2;
		for (int row = 0; row < rows; row++)
		{
			int cellY = grid.y + row * (cellHeight + verticalGap);
			for (int column = 0; column < columns; column++)
			{
				int cellX = grid.x + column * (cellWidth + horizontalGap);
				Rectangle cell = new Rectangle(cellX, cellY, cellWidth, cellHeight);
				cells.add(cell);
				slots.add(new Rectangle(
					cell.x + cellPadding,
					cell.y + cellPadding,
					SLOT_WIDTH,
					SLOT_HEIGHT));
			}
		}
		return slots;
	}

}
