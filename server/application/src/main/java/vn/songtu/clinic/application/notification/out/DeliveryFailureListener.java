package vn.songtu.clinic.application.notification.out;

/** Báo cho bối cảnh khác biết một thư không tới được người nhận. */
public interface DeliveryFailureListener {

    void undeliverable(String type, String refId);
}
