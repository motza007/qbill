package com.pmdeveloper.qbill;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Pure-Java domain models for QBill itemized bill splitting and Thai PromptPay settlement.
 */
public final class BillModels {
    public static final class Diner {
        public final String id;
        public String name;
        public boolean paid;

        public Diner(String id, String name, boolean paid) {
            this.id = (id == null || id.isEmpty()) ? UUID.randomUUID().toString() : id;
            this.name = name == null ? "Friend" : name;
            this.paid = paid;
        }
    }

    public static final class BillItem {
        public final String id;
        public String name;
        public int qty;
        public double lineTotal;
        public final List<String> assignedDinerIds = new ArrayList<>();

        public BillItem(String id, String name, int qty, double lineTotal) {
            this.id = (id == null || id.isEmpty()) ? UUID.randomUUID().toString() : id;
            this.name = name == null ? "Menu Item" : name;
            this.qty = Math.max(1, qty);
            this.lineTotal = Math.max(0.0, lineTotal);
        }
    }

    public static final class BillSession {
        public String id;
        public String restaurantName;
        public double serviceChargePct;
        public double vatPct;
        public boolean vatIncluded;
        public double discount;
        public String promptPayId;
        public long updatedAt;
        public final List<Diner> diners = new ArrayList<>();
        public final List<BillItem> items = new ArrayList<>();

        public BillSession() {
            this.id = UUID.randomUUID().toString();
            this.restaurantName = "Dining Bill";
            this.serviceChargePct = 10.0;
            this.vatPct = 7.0;
            this.vatIncluded = false;
            this.discount = 0.0;
            this.promptPayId = "";
            this.updatedAt = System.currentTimeMillis();
        }
    }

    public static final class DinerShare {
        public final Diner diner;
        public final double subtotal;
        public final double serviceCharge;
        public final double vat;
        public final double discountShare;
        public final double total;

        public DinerShare(Diner diner, double subtotal, double serviceCharge, double vat, double discountShare, double total) {
            this.diner = diner;
            this.subtotal = subtotal;
            this.serviceCharge = serviceCharge;
            this.vat = vat;
            this.discountShare = discountShare;
            this.total = total;
        }
    }

    public static final class SplitResult {
        public final List<DinerShare> shares;
        public final double itemsSubtotal;
        public final double totalServiceCharge;
        public final double totalVat;
        public final double grandTotal;

        public SplitResult(List<DinerShare> shares, double itemsSubtotal, double totalServiceCharge, double totalVat, double grandTotal) {
            this.shares = shares;
            this.itemsSubtotal = itemsSubtotal;
            this.totalServiceCharge = totalServiceCharge;
            this.totalVat = totalVat;
            this.grandTotal = grandTotal;
        }
    }

    private BillModels() {}
}
