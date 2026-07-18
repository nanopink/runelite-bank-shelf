package com.bankshelf;

final class ResolvedItem
{
	final QuickAccessData.PinnedItem pinnedItem;
	final int displayItemId;
	final int itemId;
	final int quantity;
	final int bankIndex;

	private ResolvedItem(QuickAccessData.PinnedItem pinnedItem, int displayItemId, int itemId, int quantity, int bankIndex)
	{
		this.pinnedItem = pinnedItem;
		this.displayItemId = displayItemId;
		this.itemId = itemId;
		this.quantity = quantity;
		this.bankIndex = bankIndex;
	}

	static ResolvedItem empty()
	{
		return new ResolvedItem(null, -1, -1, 0, -1);
	}

	static ResolvedItem missing(QuickAccessData.PinnedItem pinnedItem)
	{
		return new ResolvedItem(pinnedItem, pinnedItem.itemId, -1, 0, -1);
	}

	static ResolvedItem available(QuickAccessData.PinnedItem pinnedItem, int itemId, int quantity, int bankIndex)
	{
		return new ResolvedItem(pinnedItem, itemId, itemId, quantity, bankIndex);
	}

	boolean isPinned()
	{
		return pinnedItem != null;
	}

	boolean isAvailable()
	{
		return bankIndex >= 0 && itemId > 0 && quantity > 0;
	}
}
