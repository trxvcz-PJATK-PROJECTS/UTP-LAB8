package zad1;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.sql.*;
import java.sql.Date;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

public class Database {
    private final String url;
    private final TravelData data;

    public Database(String url, TravelData travelData) {
        this.url = url;
        this.data = travelData;
    }

    public void create() {
        try (Connection connection = DriverManager.getConnection(url)) {
            Statement statement = connection.createStatement();
            connection.setAutoCommit(false);
            try {
                statement.executeUpdate("CREATE TABLE offers (" +
                        "id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, " +
                        "partner_locale VARCHAR(10), " +
                        "country_iso CHAR(2), " +
                        "date_from DATE, " +
                        "date_to DATE, " +
                        "place_code VARCHAR(12), " +
                        "price DECIMAL(15,2), " +
                        "currency CHAR(3)" +
                        ")"
                );
            } catch (SQLException e) {
            }

            statement.executeUpdate("DELETE FROM offers");


            String sql = "INSERT INTO offers(partner_locale, country_iso, date_from, date_to, place_code, price, currency) " +
                    "VALUES (?,?,?,?,?,?,?)";

            try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
                for (TravelData.Offer o : data.getOffers()) {
                    preparedStatement.setString(1, o.partnerLocaleText);
                    preparedStatement.setString(2, o.countryIso);
                    preparedStatement.setDate(3, Date.valueOf(o.dateFrom));
                    preparedStatement.setDate(4, Date.valueOf(o.dateTo));
                    preparedStatement.setString(5, o.placeText.name());
                    preparedStatement.setBigDecimal(6, o.price);
                    preparedStatement.setString(7, o.currency);
                    preparedStatement.addBatch();
                }
                preparedStatement.executeBatch();
            }
            connection.commit();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }


    public void showGui() {
        final List<DbOffer> rows = loadOffersFromDb();

        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                final JFrame f = new JFrame("Travel offers");
                f.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);

                final JComboBox<String> localeBox = new JComboBox<>(new String[]{"pl_PL", "en_GB"});
                final JTextField dateFmtField = new JTextField("yyyy-MM-dd", 10);
                final JButton applyBtn = new JButton("Apply");

                final OffersTableModel model = new OffersTableModel(rows, "pl_PL", "yyyy-MM-dd");
                final JTable table = new JTable(model);
                table.setFillsViewportHeight(true);

                applyBtn.addActionListener(e -> {
                    String loc = (String) localeBox.getSelectedItem();
                    String fmt = dateFmtField.getText().trim();
                    model.setFormat(loc, fmt);
                });

                JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
                top.add(new JLabel("Locale:"));
                top.add(localeBox);
                top.add(new JLabel("Date format:"));
                top.add(dateFmtField);
                top.add(applyBtn);

                f.getContentPane().setLayout(new BorderLayout());
                f.getContentPane().add(top, BorderLayout.NORTH);
                f.getContentPane().add(new JScrollPane(table), BorderLayout.CENTER);

                f.setSize(900, 400);
                f.setLocationRelativeTo(null);
                f.setVisible(true);
            }
        });
    }


    private List<DbOffer> loadOffersFromDb() {
        List<DbOffer> out = new ArrayList<>();
        String sql = "SELECT country_iso, date_from, date_to, place_code, price, currency FROM offers ORDER BY id";
        try (Connection conn = DriverManager.getConnection(url);
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            while (rs.next()) {
                String countryIso = rs.getString(1);
                LocalDate from = rs.getDate(2).toLocalDate();
                LocalDate to = rs.getDate(3).toLocalDate();
                String placeCode = rs.getString(4);
                BigDecimal price = rs.getBigDecimal(5);
                String currency = rs.getString(6);

                out.add(new DbOffer(countryIso, from, to, placeCode, price, currency));
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return out;
    }

    private class DbOffer {
        final String countryIso;
        final LocalDate from;
        final LocalDate to;
        final String placeCode;
        final BigDecimal price;
        final String currency;

        DbOffer(String countryIso, LocalDate from, LocalDate to, String placeCode, BigDecimal price, String currency) {
            this.countryIso = countryIso;
            this.from = from;
            this.to = to;
            this.placeCode = placeCode;
            this.price = price;
            this.currency = currency;
        }
    }


    private class OffersTableModel extends AbstractTableModel {
        private final List<DbOffer> rows;

        private Locale clientLoc;
        private ResourceBundle rb;
        private DateTimeFormatter dtf;
        private NumberFormat nf;

        private String[] colNames = {"Country", "From", "To", "Place", "Price", "Currency"};
        private final String[] colKeys = {"col.country","col.from","col.to","col.place","col.price","col.currency"};
        OffersTableModel(List<DbOffer> rows, String locText, String dateFormat) {
            this.rows = rows;
            setFormat(locText, dateFormat);
        }

        void setFormat(String locText, String dateFormat) {
            this.clientLoc = parseLocale(locText);
            this.rb = ResourceBundle.getBundle("travelResource", clientLoc);

            this.dtf = DateTimeFormatter.ofPattern(dateFormat, clientLoc);

            this.nf = NumberFormat.getNumberInstance(clientLoc);
            this.nf.setMinimumFractionDigits(1);
            this.nf.setMaximumFractionDigits(1);

            String[] newCols = new String[colNames.length];
            for (int i = 0; i < colNames.length;i++){
                newCols[i] =  rb.getString(colKeys[i]);
            }
            colNames = newCols;

            fireTableDataChanged();
            fireTableStructureChanged();
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return colNames.length;
        }

        @Override
        public String getColumnName(int column) {
            return colNames[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            DbOffer o = rows.get(rowIndex);

            switch (columnIndex) {
                case 0: // kraj
                    return new Locale("", o.countryIso).getDisplayCountry(clientLoc);
                case 1: // od
                    return o.from.format(dtf);
                case 2: // do
                    return o.to.format(dtf);
                case 3: // miejsce
                    return rb.getString("place." + o.placeCode); // place.SEA itd.
                case 4: // cena
                    return nf.format(o.price);
                case 5: // waluta
                    return o.currency;
                default:
                    return "";
            }
        }

        private Locale parseLocale(String s) {
            String[] p = s.split("_");
            return (p.length == 2) ? new Locale(p[0], p[1]) : new Locale(s);
        }

    }
}

