package com.bankshelf;

import java.util.ArrayList;
import java.util.List;

final class QuickAccessData
{
	private static final String DEFAULT_SECTION_NAME = "General";
	private static final String LEGACY_DEFAULT_SECTION_NAME = "Useful";
	private static final int LEGACY_DEFAULT_TITLE_RGB = 0xFFD88A;
	private static final int LEGACY_GRID_COLUMNS = 10;
	static final int CURRENT_VERSION = 7;
	static final int GRID_COLUMNS = 16;

	int version = CURRENT_VERSION;
	List<Section> sections = new ArrayList<>();

	void normalize()
	{
		normalize(GRID_COLUMNS);
	}

	void normalize(int legacyColumns)
	{
		boolean legacyTitleColors = version < 5;
		boolean legacyDefaultTitleColor = version < 6;
		if (sections == null)
		{
			sections = new ArrayList<>();
		}

		sections.removeIf(section -> section == null);
		for (Section section : sections)
		{
			if (section.name == null || section.name.trim().isEmpty())
			{
				section.name = DEFAULT_SECTION_NAME;
			}
			if (section.items == null)
			{
				section.items = new ArrayList<>();
			}
			int titleColor = legacyTitleColors && section.titleColor == 0
				? SectionColor.ORANGE.getRgb()
				: SectionColor.normalizeRgb(section.titleColor);
			section.titleColor = legacyDefaultTitleColor && titleColor == LEGACY_DEFAULT_TITLE_RGB
				? SectionColor.ORANGE.getRgb()
				: titleColor;
		}

		if (sections.isEmpty())
		{
			sections.add(new Section(DEFAULT_SECTION_NAME));
		}

		if (version < 2)
		{
			migrateLegacyGrid(legacyColumns);
		}
		else if (version < 7)
		{
			migrateLegacyGrid(LEGACY_GRID_COLUMNS);
		}
		if (version < 3)
		{
			migrateLegacyDefaultSectionName();
		}
		version = CURRENT_VERSION;

		for (Section section : sections)
		{
			trim(section);
		}
	}

	int sectionCount()
	{
		return sections.size();
	}

	Section getSection(int index)
	{
		return sections.get(index);
	}

	int createSection(String name)
	{
		sections.add(new Section(name));
		return sections.size() - 1;
	}

	void renameSection(int index, String name)
	{
		getSection(index).name = name;
	}

	void setSectionTitleColor(int index, int titleColor)
	{
		getSection(index).titleColor = SectionColor.normalizeRgb(titleColor);
	}

	void deleteSection(int index)
	{
		if (sections.size() == 1)
		{
			getSection(0).items.clear();
			return;
		}

		sections.remove(index);
	}

	PinnedItem getItem(int sectionIndex, int slot)
	{
		if (slot < 0)
		{
			return null;
		}

		List<PinnedItem> items = getSection(sectionIndex).items;
		return slot < items.size() ? items.get(slot) : null;
	}

	void placeItem(int sectionIndex, int slot, PinnedItem item)
	{
		placeItem(sectionIndex, slot, item, PlacementMode.SWAP);
	}

	void placeItem(int sectionIndex, int slot, PinnedItem item, PlacementMode mode)
	{
		if (slot < 0 || item == null)
		{
			return;
		}

		Section section = getSection(sectionIndex);
		int existingSlot = -1;
		for (int i = 0; i < section.items.size(); i++)
		{
			PinnedItem existing = section.items.get(i);
			if (existing != null && existing.itemId == item.itemId)
			{
				existingSlot = i;
				break;
			}
		}

		if (mode == PlacementMode.INSERT)
		{
			insertItem(section, slot, item, existingSlot);
			return;
		}

		swapItem(section, slot, item, existingSlot);
	}

	boolean placeItemWithinSlots(
		int sectionIndex,
		int slot,
		PinnedItem item,
		PlacementMode mode,
		List<Integer> orderedSlots)
	{
		if (slot < 0 || item == null || !isValidSlotOrder(orderedSlots))
		{
			return false;
		}

		int targetIndex = orderedSlots.indexOf(slot);
		if (targetIndex < 0)
		{
			return false;
		}

		if (mode != PlacementMode.INSERT)
		{
			placeItem(sectionIndex, slot, item, mode);
			return true;
		}

		Section section = getSection(sectionIndex);
		List<PinnedItem> visibleItems = snapshotSlots(section, orderedSlots);
		int existingSlot = findItemSlot(section, item.itemId);
		int existingVisibleIndex = orderedSlots.indexOf(existingSlot);
		if (existingVisibleIndex >= 0)
		{
			moveVisibleItem(visibleItems, existingVisibleIndex, targetIndex, item, PlacementMode.INSERT);
			commitSlots(section, orderedSlots, visibleItems);
			return true;
		}

		if (visibleItems.get(targetIndex) != null)
		{
			int emptyIndex = firstEmptyAtOrAfter(visibleItems, targetIndex);
			if (emptyIndex < 0)
			{
				return false;
			}

			for (int index = emptyIndex; index > targetIndex; index--)
			{
				visibleItems.set(index, visibleItems.get(index - 1));
			}
		}

		visibleItems.set(targetIndex, item);
		if (existingSlot >= 0)
		{
			section.items.set(existingSlot, null);
		}
		commitSlots(section, orderedSlots, visibleItems);
		return true;
	}

	private static void swapItem(Section section, int slot, PinnedItem item, int existingSlot)
	{
		ensureSize(section.items, slot + 1);
		if (existingSlot == slot)
		{
			section.items.set(slot, item);
			trim(section);
			return;
		}

		PinnedItem displaced = section.items.get(slot);
		if (existingSlot >= 0)
		{
			section.items.set(existingSlot, displaced);
		}
		else if (displaced != null)
		{
			int empty = firstEmptySlot(section.items);
			if (empty < 0)
			{
				section.items.add(displaced);
			}
			else
			{
				section.items.set(empty, displaced);
			}
		}

		section.items.set(slot, item);
		trim(section);
	}

	private static void insertItem(Section section, int slot, PinnedItem item, int existingSlot)
	{
		if (existingSlot >= 0)
		{
			section.items.set(existingSlot, null);
		}

		ensureSize(section.items, slot + 1);
		if (section.items.get(slot) == null)
		{
			section.items.set(slot, item);
			trim(section);
			return;
		}

		int empty = firstEmptyAtOrAfter(section.items, slot);
		if (empty < 0)
		{
			section.items.add(null);
			empty = section.items.size() - 1;
		}

		for (int i = empty; i > slot; i--)
		{
			section.items.set(i, section.items.get(i - 1));
		}
		section.items.set(slot, item);
		trim(section);
	}

	PinnedItem removeItem(int sectionIndex, int slot)
	{
		Section section = getSection(sectionIndex);
		if (slot < 0 || slot >= section.items.size())
		{
			return null;
		}

		PinnedItem removed = section.items.set(slot, null);
		trim(section);
		return removed;
	}

	void moveItem(int sourceSection, int sourceSlot, int targetSection)
	{
		PinnedItem item = removeItem(sourceSection, sourceSlot);
		if (item == null)
		{
			return;
		}

		placeItem(targetSection, firstEmptySlot(targetSection), item);
	}

	void moveItemWithin(int sectionIndex, int sourceSlot, int targetSlot, PlacementMode mode)
	{
		if (sourceSlot < 0 || targetSlot < 0 || sourceSlot == targetSlot)
		{
			return;
		}

		Section section = getSection(sectionIndex);
		ensureSize(section.items, Math.max(sourceSlot, targetSlot) + 1);
		PinnedItem item = section.items.get(sourceSlot);
		if (item == null)
		{
			return;
		}

		if (mode == PlacementMode.INSERT)
		{
			if (sourceSlot < targetSlot)
			{
				for (int slot = sourceSlot; slot < targetSlot; slot++)
				{
					section.items.set(slot, section.items.get(slot + 1));
				}
			}
			else
			{
				for (int slot = sourceSlot; slot > targetSlot; slot--)
				{
					section.items.set(slot, section.items.get(slot - 1));
				}
			}
			section.items.set(targetSlot, item);
		}
		else
		{
			PinnedItem target = section.items.get(targetSlot);
			section.items.set(targetSlot, item);
			section.items.set(sourceSlot, target);
		}
		trim(section);
	}

	boolean moveItemWithinSlots(
		int sectionIndex,
		int sourceSlot,
		int targetSlot,
		PlacementMode mode,
		List<Integer> orderedSlots)
	{
		if (sourceSlot < 0
			|| targetSlot < 0
			|| sourceSlot == targetSlot
			|| !isValidSlotOrder(orderedSlots))
		{
			return false;
		}

		int sourceIndex = orderedSlots.indexOf(sourceSlot);
		int targetIndex = orderedSlots.indexOf(targetSlot);
		if (sourceIndex < 0 || targetIndex < 0)
		{
			return false;
		}

		Section section = getSection(sectionIndex);
		List<PinnedItem> visibleItems = snapshotSlots(section, orderedSlots);
		PinnedItem item = visibleItems.get(sourceIndex);
		if (item == null)
		{
			return false;
		}

		moveVisibleItem(visibleItems, sourceIndex, targetIndex, item, mode);
		commitSlots(section, orderedSlots, visibleItems);
		return true;
	}

	private static void moveVisibleItem(
		List<PinnedItem> visibleItems,
		int sourceIndex,
		int targetIndex,
		PinnedItem item,
		PlacementMode mode)
	{
		PinnedItem target = visibleItems.get(targetIndex);
		if (mode != PlacementMode.INSERT || target == null)
		{
			visibleItems.set(sourceIndex, target);
			visibleItems.set(targetIndex, item);
			return;
		}

		if (sourceIndex < targetIndex)
		{
			for (int index = sourceIndex; index < targetIndex; index++)
			{
				visibleItems.set(index, visibleItems.get(index + 1));
			}
		}
		else
		{
			for (int index = sourceIndex; index > targetIndex; index--)
			{
				visibleItems.set(index, visibleItems.get(index - 1));
			}
		}
		visibleItems.set(targetIndex, item);
	}

	private static boolean isValidSlotOrder(List<Integer> orderedSlots)
	{
		if (orderedSlots == null || orderedSlots.isEmpty())
		{
			return false;
		}

		for (Integer slot : orderedSlots)
		{
			if (slot == null || slot < 0)
			{
				return false;
			}
		}
		return true;
	}

	private static List<PinnedItem> snapshotSlots(Section section, List<Integer> orderedSlots)
	{
		List<PinnedItem> snapshot = new ArrayList<>(orderedSlots.size());
		for (int slot : orderedSlots)
		{
			snapshot.add(slot < section.items.size() ? section.items.get(slot) : null);
		}
		return snapshot;
	}

	private static void commitSlots(
		Section section,
		List<Integer> orderedSlots,
		List<PinnedItem> visibleItems)
	{
		int highestSlot = -1;
		for (int slot : orderedSlots)
		{
			highestSlot = Math.max(highestSlot, slot);
		}
		ensureSize(section.items, highestSlot + 1);
		for (int index = 0; index < orderedSlots.size(); index++)
		{
			section.items.set(orderedSlots.get(index), visibleItems.get(index));
		}
		trim(section);
	}

	private static int findItemSlot(Section section, int itemId)
	{
		for (int slot = 0; slot < section.items.size(); slot++)
		{
			PinnedItem existing = section.items.get(slot);
			if (existing != null && existing.itemId == itemId)
			{
				return slot;
			}
		}
		return -1;
	}

	private void migrateLegacyGrid(int legacyColumns)
	{
		int safeLegacyColumns = Math.max(1, Math.min(GRID_COLUMNS, legacyColumns));
		if (safeLegacyColumns == GRID_COLUMNS)
		{
			return;
		}

		for (Section section : sections)
		{
			List<PinnedItem> migrated = new ArrayList<>();
			for (int legacySlot = 0; legacySlot < section.items.size(); legacySlot++)
			{
				PinnedItem item = section.items.get(legacySlot);
				if (item == null)
				{
					continue;
				}

				int row = legacySlot / safeLegacyColumns;
				int column = legacySlot % safeLegacyColumns;
				int absoluteSlot = row * GRID_COLUMNS + column;
				ensureSize(migrated, absoluteSlot + 1);
				migrated.set(absoluteSlot, item);
			}
			section.items = migrated;
			trim(section);
		}
	}

	private void migrateLegacyDefaultSectionName()
	{
		if (!sections.isEmpty()
			&& LEGACY_DEFAULT_SECTION_NAME.equals(sections.get(0).name))
		{
			sections.get(0).name = DEFAULT_SECTION_NAME;
		}
	}

	int firstEmptySlot(int sectionIndex)
	{
		List<PinnedItem> items = getSection(sectionIndex).items;
		for (int i = 0; i < items.size(); i++)
		{
			if (items.get(i) == null)
			{
				return i;
			}
		}
		return items.size();
	}

	int pageCount(int sectionIndex, int visibleRows)
	{
		int safeRows = Math.max(1, visibleRows);
		List<PinnedItem> items = getSection(sectionIndex).items;
		for (int slot = items.size() - 1; slot >= 0; slot--)
		{
			if (items.get(slot) != null)
			{
				int highestRow = slot / GRID_COLUMNS;
				return highestRow / safeRows + 1;
			}
		}
		return 1;
	}

	static int visibleSlotToAbsolute(int visibleSlot, int page, int visibleRows, int visibleColumns)
	{
		int safeColumns = Math.max(1, Math.min(GRID_COLUMNS, visibleColumns));
		int safeRows = Math.max(1, visibleRows);
		int row = Math.max(0, page) * safeRows + Math.max(0, visibleSlot) / safeColumns;
		int column = Math.max(0, visibleSlot) % safeColumns;
		return row * GRID_COLUMNS + column;
	}

	boolean isSectionEmpty(int sectionIndex)
	{
		for (PinnedItem item : getSection(sectionIndex).items)
		{
			if (item != null)
			{
				return false;
			}
		}
		return true;
	}

	private static void ensureSize(List<PinnedItem> items, int size)
	{
		while (items.size() < size)
		{
			items.add(null);
		}
	}

	private static int firstEmptyAtOrAfter(List<PinnedItem> items, int start)
	{
		for (int i = start; i < items.size(); i++)
		{
			if (items.get(i) == null)
			{
				return i;
			}
		}
		return -1;
	}

	private static int firstEmptySlot(List<PinnedItem> items)
	{
		for (int i = 0; i < items.size(); i++)
		{
			if (items.get(i) == null)
			{
				return i;
			}
		}
		return -1;
	}

	private static void trim(Section section)
	{
		int end = section.items.size();
		while (end > 0 && section.items.get(end - 1) == null)
		{
			end--;
		}
		if (end < section.items.size())
		{
			section.items.subList(end, section.items.size()).clear();
		}
	}

	static final class Section
	{
		String name;
		int titleColor = SectionColor.ORANGE.getRgb();
		List<PinnedItem> items = new ArrayList<>();

		Section()
		{
		}

		Section(String name)
		{
			this.name = name;
		}
	}

	static final class PinnedItem
	{
		int itemId;
		boolean matchVariations;

		PinnedItem()
		{
		}

		PinnedItem(int itemId, boolean matchVariations)
		{
			this.itemId = itemId;
			this.matchVariations = matchVariations;
		}
	}

}
