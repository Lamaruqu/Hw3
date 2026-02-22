public class CatalogExceptions {

    // Base exception
    public static class BookCatalogException extends Exception {
        public BookCatalogException(String message) {
            super(message);
        }
    }

    // ISBN is not exactly 13 digits or contains non-numeric
    public static class InvalidISBNException extends BookCatalogException {
        public InvalidISBNException(String message) {
            super(message);
        }
    }

    // More than one book with same ISBN found (or duplicate during add)
    public static class DuplicateISBNException extends BookCatalogException {
        public DuplicateISBNException(String message) {
            super(message);
        }
    }

    // Missing fields, empty title/author, bad copies, wrong structure, etc.
    public static class MalformedBookEntryException extends BookCatalogException {
        public MalformedBookEntryException(String message) {
            super(message);
        }
    }

    // args.length < 2
    public static class InsufficientArgumentsException extends BookCatalogException {
        public InsufficientArgumentsException(String message) {
            super(message);
        }
    }

    // args[0] does not end with .txt
    public static class InvalidFileNameException extends BookCatalogException {
        public InvalidFileNameException(String message) {
            super(message);
        }
    }
}