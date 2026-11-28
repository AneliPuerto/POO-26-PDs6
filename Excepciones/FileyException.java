package Excepciones;

public class FileyException extends Exception {

    public FileyException(String mensaje) {
        super(mensaje);
    }

    public FileyException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
