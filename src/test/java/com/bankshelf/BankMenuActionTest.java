package com.bankshelf;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class BankMenuActionTest
{
	@Test
	public void withdrawOneUsesTheDefaultOperationWhenOneIsTheDefaultQuantity()
	{
		assertEquals(0, BankShelfPlugin.withdrawOneActionIndex(0));
	}

	@Test
	public void withdrawOneUsesTheDedicatedOperationForEveryOtherDefaultQuantity()
	{
		assertEquals(1, BankShelfPlugin.withdrawOneActionIndex(1));
		assertEquals(1, BankShelfPlugin.withdrawOneActionIndex(2));
		assertEquals(1, BankShelfPlugin.withdrawOneActionIndex(3));
		assertEquals(1, BankShelfPlugin.withdrawOneActionIndex(4));
	}

	@Test
	public void normalClicksUseTheSelectedBankDefaultQuantity()
	{
		assertEquals(1, BankShelfPlugin.defaultWithdrawQuantity(0, 42, 500));
		assertEquals(5, BankShelfPlugin.defaultWithdrawQuantity(1, 42, 500));
		assertEquals(10, BankShelfPlugin.defaultWithdrawQuantity(2, 42, 500));
		assertEquals(42, BankShelfPlugin.defaultWithdrawQuantity(3, 42, 500));
		assertEquals(500, BankShelfPlugin.defaultWithdrawQuantity(4, 42, 500));
	}

	@Test
	public void normalClickMenuMetadataMatchesTheSelectedDefaultQuantity()
	{
		assertEquals("Withdraw-1", BankShelfPlugin.defaultWithdrawOption(0, 42));
		assertEquals("Withdraw-5", BankShelfPlugin.defaultWithdrawOption(1, 42));
		assertEquals("Withdraw-10", BankShelfPlugin.defaultWithdrawOption(2, 42));
		assertEquals("Withdraw-42", BankShelfPlugin.defaultWithdrawOption(3, 42));
		assertEquals("Withdraw-All", BankShelfPlugin.defaultWithdrawOption(4, 42));
	}
}
