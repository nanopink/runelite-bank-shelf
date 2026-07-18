package com.bankshelf;

public enum PlacementMode
{
	SWAP("Swap"),
	INSERT("Insert");

	private final String displayName;

	PlacementMode(String displayName)
	{
		this.displayName = displayName;
	}

	@Override
	public String toString()
	{
		return displayName;
	}
}
