import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.h2.tools.RunScript;

import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.List;
import java.util.Objects;

public class Main {
    private static final String DB_URL = "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1";

    public static void main(String[] args) {
        try (Connection conn = DriverManager.getConnection(DB_URL, "sa", "")) {

            try (Reader reader = resourceReader("/music-create.sql")) {
                RunScript.execute(conn, reader);
            }
            System.out.println("music-create.sql выполнен.\n");

            System.out.println("1: Все композиции ");
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT id, name FROM study.music")) {
                while (rs.next()) {
                    System.out.println(rs.getInt("id") + ": " + rs.getString("name"));
                }
            }

            System.out.println("\n2: Композиции без 'm' и 't' ");
            String sql2 = "SELECT id, name FROM study.music " +
                    "WHERE LOWER(name) NOT LIKE '%m%' AND LOWER(name) NOT LIKE '%t%'";
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(sql2)) {
                while (rs.next()) {
                    System.out.println(rs.getInt("id") + ": " + rs.getString("name"));
                }
            }

            System.out.println("\n3: Добавление композиции ");
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO study.music (name) VALUES (?)")) {
                ps.setString(1, "Bohemian Rhapsody");
                ps.executeUpdate();
                System.out.println("Добавлено: Bohemian Rhapsody");
            }

            System.out.println("\n4: Загрузка из books.json ");
            try (Statement st = conn.createStatement()) {
                st.execute("CREATE TABLE IF NOT EXISTS visitors (" +
                        "id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(255) UNIQUE NOT NULL)");
                st.execute("CREATE TABLE IF NOT EXISTS books (" +
                        "id INT AUTO_INCREMENT PRIMARY KEY, title VARCHAR(255) UNIQUE NOT NULL, year INT NOT NULL)");
            }
            loadJson(conn);
            System.out.println("JSON загружен, дубликаты исключены.");

            System.out.println("\n5: Книги по году издания ");
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT title, year FROM books ORDER BY year ASC")) {
                while (rs.next()) {
                    System.out.println(rs.getInt("year") + " — " + rs.getString("title"));
                }
            }

            System.out.println("\n6: Книги до 2000 года ");
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT title, year FROM books WHERE year < 2000")) {
                while (rs.next()) {
                    System.out.println(rs.getInt("year") + " — " + rs.getString("title"));
                }
            }

            System.out.println("\n7: Данные о себе ");
            addMyData(conn);

            System.out.println("\n8: Удаление таблиц ");
            try (Statement st = conn.createStatement()) {
                st.execute("DROP TABLE books");
                st.execute("DROP TABLE visitors");
                System.out.println("Таблицы books и visitors удалены.");
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static Reader resourceReader(String path) {
        return new InputStreamReader(
                Objects.requireNonNull(Main.class.getResourceAsStream(path), path + " не найден"),
                StandardCharsets.UTF_8);
    }

    private static void loadJson(Connection conn) throws Exception {
        Gson gson = new Gson();
        Type type = new TypeToken<List<VisitorData>>() {}.getType();
        try (Reader reader = resourceReader("/books.json")) {
            List<VisitorData> data = gson.fromJson(reader, type);

            String insVisitor = "INSERT INTO visitors (name) SELECT ? " +
                    "WHERE NOT EXISTS (SELECT 1 FROM visitors WHERE name = ?)";
            String insBook = "INSERT INTO books (title, year) SELECT ?, ? " +
                    "WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = ?)";

            try (PreparedStatement pv = conn.prepareStatement(insVisitor);
                 PreparedStatement pb = conn.prepareStatement(insBook)) {
                for (VisitorData v : data) {
                    pv.setString(1, v.visitor);
                    pv.setString(2, v.visitor);
                    pv.executeUpdate();
                    for (BookData b : v.books) {
                        pb.setString(1, b.title);
                        pb.setInt(2, b.year);
                        pb.setString(3, b.title);
                        pb.executeUpdate();
                    }
                }
            }
        }
    }

    private static void addMyData(Connection conn) throws SQLException {
        String myName = "Васильев Влад";
        String myBook = "Чистый код";
        int myYear = 2008;

        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO visitors (name) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM visitors WHERE name = ?)")) {
            ps.setString(1, myName);
            ps.setString(2, myName);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO books (title, year) SELECT ?, ? WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = ?)")) {
            ps.setString(1, myBook);
            ps.setInt(2, myYear);
            ps.setString(3, myBook);
            ps.executeUpdate();
        }

        try (PreparedStatement ps = conn.prepareStatement("SELECT name FROM visitors WHERE name = ?")) {
            ps.setString(1, myName);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) System.out.println("Посетитель: " + rs.getString("name"));
            }
        }
        try (PreparedStatement ps = conn.prepareStatement("SELECT title, year FROM books WHERE title = ?")) {
            ps.setString(1, myBook);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    System.out.println("Книга: " + rs.getString("title") + " (" + rs.getInt("year") + ")");
            }
        }
    }

    static class VisitorData {
        String visitor;
        List<BookData> books;
    }

    static class BookData {
        String title;
        int year;
    }
}