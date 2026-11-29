package com.grim3212.assorted.crates.api.crates;

public enum CrateLayout {
	SINGLE("single", 1, new int[] { 0 }, new int[] { 32 }),
	DOUBLE("double", 2, new int[] { 0, 1 }, new int[] { 16, 16 }),
	TRIPLE("triple", 3, new int[] { 0, 1, 2 }, new int[] { 16, 8, 8 }),
	QUADRUPLE("quadruple", 4, new int[] { 0, 1, 2, 3 }, new int[] { 8, 8, 8, 8 });

	private final String name;
	private final int numStacks;
	private final int[] slots;
	private final int[] slotsBaseStacks;

	private CrateLayout(String name, int numStacks, int[] slots, int[] slotsBaseStacks) {
		this.name = name;
		this.numStacks = numStacks;
		this.slots = slots;
		this.slotsBaseStacks = slotsBaseStacks;
	}
	
	public String getName() {
		return name;
	}

	public int getNumStacks() {
		return numStacks;
	}
	
	public int[] getSlots() {
		return slots;
	}
	
	public int[] getSlotsBaseStacks() {
		return slotsBaseStacks;
	}
	
	/**
	 * The slot at a point on the crate's face, as someone reading it sees it: {@code right} and
	 * {@code up} both run from 0 to 1.
	 */
	public int getSlotAt(double right, double up) {
		boolean top = up > 0.5D;
		boolean left = right < 0.5D;
		return switch (this) {
			case SINGLE -> 0;
			case DOUBLE -> top ? 0 : 1;
			case TRIPLE -> top ? 0 : left ? 1 : 2;
			case QUADRUPLE -> (top ? 0 : 2) + (left ? 0 : 1);
		};
	}
}
