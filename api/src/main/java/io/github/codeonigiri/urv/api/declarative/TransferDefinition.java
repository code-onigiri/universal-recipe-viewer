package io.github.codeonigiri.urv.api.declarative;

import java.util.Objects;

public final class TransferDefinition {
    private final String categoryId;
    private final String menuTypeId;
    private final int recipeSlotStart;
    private final int recipeSlotCount;
    private final int inventorySlotStart;
    private final int inventorySlotCount;

    private TransferDefinition(Builder builder) {
        categoryId = builder.categoryId;
        menuTypeId = builder.menuTypeId;
        recipeSlotStart = builder.recipeSlotStart;
        recipeSlotCount = builder.recipeSlotCount;
        inventorySlotStart = builder.inventorySlotStart;
        inventorySlotCount = builder.inventorySlotCount;
    }

    public static Builder builder(String categoryId, String menuTypeId) {
        return new Builder(categoryId, menuTypeId);
    }

    public String getCategoryId() { return categoryId; }
    public String getMenuTypeId() { return menuTypeId; }
    public int getRecipeSlotStart() { return recipeSlotStart; }
    public int getRecipeSlotCount() { return recipeSlotCount; }
    public int getInventorySlotStart() { return inventorySlotStart; }
    public int getInventorySlotCount() { return inventorySlotCount; }

    public static final class Builder {
        private final String categoryId;
        private final String menuTypeId;
        private int recipeSlotStart;
        private int recipeSlotCount;
        private int inventorySlotStart;
        private int inventorySlotCount;

        private Builder(String categoryId, String menuTypeId) {
            this.categoryId = Objects.requireNonNull(categoryId, "categoryId");
            this.menuTypeId = Objects.requireNonNull(menuTypeId, "menuTypeId");
        }

        public Builder recipeSlots(int start, int count) {
            checkRange(start, count);
            recipeSlotStart = start;
            recipeSlotCount = count;
            return this;
        }

        public Builder inventorySlots(int start, int count) {
            checkRange(start, count);
            inventorySlotStart = start;
            inventorySlotCount = count;
            return this;
        }

        public TransferDefinition build() {
            return new TransferDefinition(this);
        }

        private static void checkRange(int start, int count) {
            if (start < 0 || count < 0 || start > Integer.MAX_VALUE - count) {
                throw new IllegalArgumentException("Invalid slot range");
            }
        }
    }
}
