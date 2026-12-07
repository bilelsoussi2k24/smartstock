package com.smartstock.exception;

/**
 * Exception levée lorsqu'une vente ou une sortie de stock demande
 * une quantité supérieure à la quantité disponible.
 *
 * <p>بالدارجة: كان العميل يطلب كمية أكبر من اللي عندنا في المخزون،
 * ما نسمحوش بالبيع ونطلعو هذي الـ exception مع التفاصيل.</p>
 */
public class StockInsuffisantException extends RuntimeException {

    public StockInsuffisantException(String message) {
        super(message);
    }

    public StockInsuffisantException(String nomProduit, int stockDisponible, int quantiteDemandee) {
        super("Stock insuffisant pour « " + nomProduit + " » : disponible = "
                + stockDisponible + ", demandé = " + quantiteDemandee + ".");
    }
}
