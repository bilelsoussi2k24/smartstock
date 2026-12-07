package com.smartstock.exception;

/**
 * Exception levée lorsqu'une donnée saisie ou calculée est invalide
 * (nom vide, prix négatif, quantité incorrecte, etc.).
 *
 * <p>بالدارجة: هذي exception تطلع كي المستعمل يدخل معلومة غالطة،
 * كمثلاً سعر سالب ولا اسم فارغ. نستعملوها باش نعطيوه رسالة واضحة
 * بدل ما يطيح البرنامج.</p>
 */
public class DonneeInvalideException extends RuntimeException {

    public DonneeInvalideException(String message) {
        super(message);
    }
}
