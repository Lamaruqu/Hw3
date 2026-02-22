import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class CatalogManager {

    private final Path catalogPath;
    private final Path errorsLogPath;

    private final List<Book> books = new ArrayList<>();
    private int loadErrorsCount = 0;

    private static final DateTimeFormatter LOG_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    public CatalogManager(Path catalogPath, Path errorsLogPath) {
        this.catalogPath = catalogPath;
        this.errorsLogPath = errorsLogPath;
    }

    public int getLoadErrorsCount() {
        return loadErrorsCount;
    }

    // Reads catalog, logs invalid lines, returns number of valid records
    public int loadCatalog() throws IOException {
        books.clear();
        loadErrorsCount = 0;
        int valid = 0;

        try (BufferedReader br = Files.newBufferedReader(catalogPath)) {
            String line;
            while ((line = br.readLine()) != null) {
                String raw = line;

                if (raw.trim().isEmpty()) {
                    loadErrorsCount++;
                    log(raw, new CatalogExceptions.MalformedBookEntryException("Empty line"));
                    continue;
                }

                try {
                    Book b = CatalogParser.parseLine(raw);
                    books.add(b);
                    valid++;
                } catch (CatalogExceptions.BookCatalogException e) {
                    loadErrorsCount++;
                    log(raw, e);
                }
            }
        }
        return valid;
    }

    public List<Book> searchByTitle(String keyword) {
        String k = keyword.toLowerCase();
        List<Book> matches = new ArrayList<>();
        for (Book b : books) {
            if (b.getTitle().toLowerCase().contains(k)) {
                matches.add(b);
            }
        }
        return matches;
    }

    public Book searchByIsbn(String isbn) throws CatalogExceptions.DuplicateISBNException {
        Book found = null;
        int count = 0;

        for (Book b : books) {
            if (b.getIsbn().equals(isbn)) {
                found = b;
                count++;
            }
        }

        if (count > 1) {
            throw new CatalogExceptions.DuplicateISBNException("More than one book found with ISBN: " + isbn);
        }
        return found; // null if not found
    }

    public Book addBook(String record) throws CatalogExceptions.BookCatalogException, IOException {
        // Parse & validate
        Book newBook = CatalogParser.parseLine(record);

        // Prevent duplicate ISBN (helpful)
        for (Book b : books) {
            if (b.getIsbn().equals(newBook.getIsbn())) {
                throw new CatalogExceptions.DuplicateISBNException(
                        "ISBN already exists in catalog: " + newBook.getIsbn()
                );
            }
        }

        books.add(newBook);

        // Keep sorted by title (case-insensitive)
        books.sort(Comparator.comparing(b -> b.getTitle().toLowerCase()));

        // Rewrite file sorted
        try (BufferedWriter bw = Files.newBufferedWriter(
                catalogPath, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE
        )) {
            for (Book b : books) {
                bw.write(b.toFileLine());
                bw.newLine();
            }
        }
        return newBook;
    }

    // --- Logging ---
    private void log(String offendingText, Exception e) {
        quickLog(errorsLogPath, offendingText, e);
    }

    // Static so main can log even if manager construction fails
    public static void quickLog(Path errorsLogPath, String offendingText, Exception e) {
        String timestamp = LocalDateTime.now().format(LOG_TIME);
        String type = e.getClass().getSimpleName();
        String msg = e.getMessage();

        String line = "[" + timestamp + "] INVALID: \"" + offendingText + "\" - " + type + ": " + msg;

        try {
            Files.writeString(errorsLogPath, line + System.lineSeparator(),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException io) {
            System.out.println("Warning: Could not write to errors.log (" + io.getMessage() + ")");
        }
    }
}