package com.bankshelf;

import java.util.Arrays;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class PanelViewTest
{
	@Test
	public void cachesPanelMetadataUsedDuringRendering()
	{
		PanelGeometry geometry = PanelGeometry.create(2, 1, 5, 5, 2, 5);
		PanelView view = new PanelView(
			geometry,
			2,
			1,
			3,
			Arrays.asList(
				ResolvedItem.empty(),
				ResolvedItem.missing(new QuickAccessData.PinnedItem(100, false))));

		assertEquals(3, view.pageCount);
		assertTrue(view.hasPinnedItems);

		PanelView pendingMove = view.withPendingMoveSource(1);
		assertSame(geometry, pendingMove.geometry);
		assertEquals(3, pendingMove.pageCount);
		assertTrue(pendingMove.hasPinnedItems);
	}

	@Test
	public void reportsAnEmptyPanelWithoutRescanningAtRenderTime()
	{
		PanelView view = new PanelView(
			PanelGeometry.create(1, 1, 5, 5, 2, 5),
			1,
			1,
			1,
			Arrays.asList(ResolvedItem.empty()));

		assertFalse(view.hasPinnedItems);
	}
}
