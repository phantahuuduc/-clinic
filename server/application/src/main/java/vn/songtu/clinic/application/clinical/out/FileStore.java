package vn.songtu.clinic.application.clinical.out;

public interface FileStore {

    void put(String key, byte[] content);

    byte[] get(String key);
}
