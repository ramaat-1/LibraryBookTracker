import java.io.File;
import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class LibraryBookTracker {

    public static void main(String[] args) {

        try {
            if (args.length < 2) {
                throw new InsufficientArgumentsException(
                        "Program requires <catalogFile.txt> and <operationArgument>");
            }

            String catalogPath = args[0];
            String operationArg = args[1];

            if (!catalogPath.toLowerCase().endsWith(".txt")) {
                throw new InvalidFileNameException(
                        "Catalog file must be a .txt file");
            }

            File catalogFile = new File(catalogPath);

            if (!catalogFile.exists()) {
                File parent = catalogFile.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
                catalogFile.createNewFile();
            }

            System.out.println("Basic validation passed.");

            List<Book> books = new ArrayList<>();
            int errorCount = 0;
            int validCount = 0;

            // قراءة الملف
            try (BufferedReader reader = new BufferedReader(new FileReader(catalogFile))) {
                String line;

                while ((line = reader.readLine()) != null) {
                    try {
                        if (line.trim().isEmpty()) continue;

                        String[] parts = line.split(":");

                        if (parts.length != 4) {
                            throw new MalformedBookEntryException("Line does not have 4 fields");
                        }

                        String title = parts[0].trim();
                        String author = parts[1].trim();
                        String isbn = parts[2].trim();
                        String copiesStr = parts[3].trim();

                        if (title.isEmpty() || author.isEmpty()) {
                            throw new MalformedBookEntryException("Title or author is empty");
                        }

                        if (!isbn.matches("\\d{13}")) {
                            throw new InvalidISBNException("ISBN must be exactly 13 digits");
                        }

                        int copies;
                        try {
                            copies = Integer.parseInt(copiesStr);
                            if (copies <= 0) {
                                throw new MalformedBookEntryException("Copies must be positive");
                            }
                        } catch (NumberFormatException e) {
                            throw new MalformedBookEntryException("Copies is not a number");
                        }

                        Book book = new Book(title, author, isbn, copies);
                        books.add(book);
                        validCount++;

                    } catch (BookCatalogException e) {
                        errorCount++;
                        System.err.println("Invalid line skipped: " + line);
                        logError(catalogFile, line, e);
                    }
                }
            }

            System.out.println("Valid records: " + validCount);
            System.out.println("Errors encountered: " + errorCount);

            // تحديد نوع العملية
            boolean isIsbnSearch = operationArg.matches("\\d{13}");
            boolean isAddOperation = operationArg.chars().filter(ch -> ch == ':').count() == 3;

            System.out.println("Operation argument: " + operationArg);

            if (isIsbnSearch) {
               System.out.println("Detected operation: ISBN search");
               isbnSearch(books, operationArg);
           } else if (isAddOperation) {
               System.out.println("Detected operation: Add new book");
               int added = addBook(books, operationArg, catalogFile);
               System.out.println("Books added: " + added);
            } else {
                System.out.println("Detected operation: Title search");
                titleSearch(books, operationArg);
            }

        } catch (BookCatalogException e) {
            System.err.println("ERROR: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("Unexpected error: " + e.getMessage());
        }

        System.out.println("Thank you for using the Library Book Tracker.");
    }

    // ================== خارج main ==================

    private static void printHeader() {
        System.out.printf("%-30s %-20s %-15s %5s%n",
                "Title", "Author", "ISBN", "Copy");
        System.out.println("--------------------------------------------------------------------------");
    }

    private static void titleSearch(List<Book> books, String keyword) {
        int results = 0;
        String key = keyword.toLowerCase();

        printHeader();
        for (Book b : books) {
            if (b.getTitle().toLowerCase().contains(key)) {
                b.printRow();
                results++;
            }
        }

        System.out.println();
        System.out.println("Search results: " + results);
    }
    private static void isbnSearch(List<Book> books, String isbn)
        throws DuplicateISBNException {

    List<Book> matches = new ArrayList<>();

    for (Book b : books) {
        if (b.getIsbn().equals(isbn)) {
            matches.add(b);
        }
    }

    if (matches.size() > 1) {
        throw new DuplicateISBNException(
                "Multiple books found with the same ISBN: " + isbn);
    }

    printHeader();

    if (matches.size() == 1) {
        matches.get(0).printRow();
    }

    System.out.println();
    System.out.println("Search results: " + matches.size());



  }
  private static int addBook(List<Book> books, String record, File catalogFile)
        throws BookCatalogException, Exception {

    String[] parts = record.split(":");

    if (parts.length != 4) {
        throw new MalformedBookEntryException("New record must have 4 fields");
    }

    String title = parts[0].trim();
    String author = parts[1].trim();
    String isbn = parts[2].trim();
    String copiesStr = parts[3].trim();

    if (title.isEmpty() || author.isEmpty()) {
        throw new MalformedBookEntryException("Title or author is empty");
    }

    if (!isbn.matches("\\d{13}")) {
        throw new InvalidISBNException("ISBN must be exactly 13 digits");
    }

    int copies;
    try {
        copies = Integer.parseInt(copiesStr);
        if (copies <= 0) {
            throw new MalformedBookEntryException("Copies must be positive");
        }
    } catch (NumberFormatException e) {
        throw new MalformedBookEntryException("Copies is not a number");
    }

    Book newBook = new Book(title, author, isbn, copies);
    books.add(newBook);

    books.sort((a, b) -> a.getTitle().compareToIgnoreCase(b.getTitle()));

    try (java.io.PrintWriter writer = new java.io.PrintWriter(catalogFile)) {
        for (Book b : books) {
            writer.println(
                    b.getTitle() + ":" +
                    b.getAuthor() + ":" +
                    b.getIsbn() + ":" +
                    b.getCopies());
        }
    }

    printHeader();
    newBook.printRow();

    return 1; 
}
private static void logError(File catalogFile, String badLine, Exception e) {
    try {
        File logFile = new File(catalogFile.getParent(), "errors.log");

        DateTimeFormatter fmt =
                DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

        try (PrintWriter out = new PrintWriter(new FileWriter(logFile, true))) {
            out.println("[" + LocalDateTime.now().format(fmt) + "] "
                    + "INVALID LINE: \"" + badLine + "\" - "
                    + e.getClass().getSimpleName() + ": "
                    + e.getMessage());
        }

    } catch (Exception ex) {
        System.err.println("Failed to write to errors.log");
    }
}
}