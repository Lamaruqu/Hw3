public class CatalogParser {

    public static Book parseLine(String line) throws CatalogExceptions.BookCatalogException {
        String[] parts = line.split(":", -1);
        if (parts.length != 4) {
            throw new CatalogExceptions.MalformedBookEntryException(
                    "Line must have exactly 4 fields separated by ':'"
            );
        }

        String title = parts[0].trim();
        String author = parts[1].trim();
        String isbn = parts[2].trim();
        String copiesStr = parts[3].trim();

        if (title.isEmpty()) throw new CatalogExceptions.MalformedBookEntryException("Title is empty");
        if (author.isEmpty()) throw new CatalogExceptions.MalformedBookEntryException("Author is empty");

        if (!isbn.matches("\\d{13}")) {
            throw new CatalogExceptions.InvalidISBNException("ISBN must be exactly 13 digits");
        }

        int copies;
        try {
            copies = Integer.parseInt(copiesStr);
        } catch (NumberFormatException e) {
            throw new CatalogExceptions.MalformedBookEntryException("Copies is not an integer");
        }
        if (copies <= 0) {
            throw new CatalogExceptions.MalformedBookEntryException("Copies must be a positive integer");
        }

        return new Book(title, author, isbn, copies);
    }
}