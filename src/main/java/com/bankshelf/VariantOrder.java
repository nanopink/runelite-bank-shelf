package com.bankshelf;

public enum VariantOrder
{
	PINNED_ITEM("Prefer pinned item"),
	LOWEST_CHARGES("Lowest charges or doses"),
	HIGHEST_CHARGES("Highest charges or doses");

	private final String displayName;

	VariantOrder(String displayName)
	{
		this.displayName = displayName;
	}

	@Override
	public String toString()
	{
		return displayName;
	}
}
