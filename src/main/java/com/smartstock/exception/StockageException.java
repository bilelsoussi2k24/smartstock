package com.smartstock.exception;

/**
 * Exception levée lorsqu'une opération de sauvegarde ou de chargement échoue.
 *
 * <p>بالدارجة: كان الملف ما يتقراش ولا ما يتكتبش (صلاحيات، قرص عامر،
 * ملف مقفل...)، نطلعو هذي الـ exception برسالة واضحة، والبرنامج
 * يكمل يخدم بالبيانات اللي في الذاكرة.</p>
 */
public class StockageException extends RuntimeException {

    public StockageException(String message) {
        super(message);
    }

    public StockageException(String message, Throwable cause) {
        super(message, cause);
    }
}
