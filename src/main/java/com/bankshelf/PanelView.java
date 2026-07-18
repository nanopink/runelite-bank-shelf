package com.bankshelf;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class PanelView
{
	private static final int DEFAULT_COLUMNS = 5;
	private static final int DEFAULT_ROWS = 5;
	private static final int DEFAULT_SPACING = 5;
	private static final int DEFAULT_CELL_PADDING = 2;
	private static final int DEFAULT_PADDING = 5;

	final PanelGeometry geometry;
	final int columns;
	final int rows;
	final int pageCount;
	final List<ResolvedItem> items;
	final boolean hasPinnedItems;
	final int pendingMoveSourceSlot;

	PanelView(
		PanelGeometry geometry,
		int columns,
		int rows,
		int pageCount,
		List<ResolvedItem> items)
	{
		this(geometry, columns, rows, pageCount, items, containsPinnedItem(items), -1);
	}

	private PanelView(
		PanelGeometry geometry,
		int columns,
		int rows,
		int pageCount,
		List<ResolvedItem> items,
		boolean hasPinnedItems,
		int pendingMoveSourceSlot)
	{
		this.geometry = geometry;
		this.columns = columns;
		this.rows = rows;
		this.pageCount = Math.max(1, pageCount);
		this.items = Collections.unmodifiableList(new ArrayList<>(items));
		this.hasPinnedItems = hasPinnedItems;
		this.pendingMoveSourceSlot = pendingMoveSourceSlot;
	}

	PanelView withPendingMoveSource(int visibleSlot)
	{
		return new PanelView(
			geometry,
			columns,
			rows,
			pageCount,
			items,
			hasPinnedItems,
			visibleSlot);
	}

	private static boolean containsPinnedItem(List<ResolvedItem> items)
	{
		for (ResolvedItem item : items)
		{
			if (item.isPinned())
			{
				return true;
			}
		}
		return false;
	}

	static PanelView initial()
	{
		return new PanelView(
			PanelGeometry.create(
				DEFAULT_COLUMNS,
				DEFAULT_ROWS,
				DEFAULT_SPACING,
			DEFAULT_SPACING,
			DEFAULT_CELL_PADDING,
			DEFAULT_PADDING),
			DEFAULT_COLUMNS,
			DEFAULT_ROWS,
			1,
			Collections.emptyList());
	}
}
