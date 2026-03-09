package zad1;


import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.NumberFormat;
import java.text.ParseException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;


public class TravelData {
    private final List<Offer> offers = new ArrayList<>();

    public TravelData(File dataDir) {
        for (File file : dataDir.listFiles()) {
            if (file.isFile()) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(Files.newInputStream(file.toPath()), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        line = line.trim();
                        if (line.isEmpty()) continue;

                        String[] p = line.split("\t");

                        if (p.length != 7) {
                            throw new IllegalArgumentException("Zła liczba kolumn (ma być 7) otrzymano " + p.length + " w pliku " + file.getName() + " : " + line.replace("\t", " "));
                        }
                        Locale partnerLoc = parseLocale(p[0]);
                        String countryIso = parseCountryNameToIso(p[1], partnerLoc);
                        if (countryIso == null) throw new IllegalArgumentException("Nie znam kraju: " + p[1] + " dla " + partnerLoc);
                        Place place = parsePlace(p[4], partnerLoc);
                        BigDecimal price = parsePrice(p[5], partnerLoc);
                        offers.add(new Offer(p[0], countryIso, LocalDate.parse(p[2]), LocalDate.parse(p[3]),place, price, p[6]));
                    }

                } catch (IOException e) {
                    throw new RuntimeException("Błąd czytania: " + file.getAbsolutePath(), e);
                }
            }
        }
    }

    private static Place parsePlace(String txt, Locale partnerloc) {
        String t = txt.trim().toLowerCase(Locale.ROOT);
        String tag = partnerloc.toString();
        if (tag.startsWith("pl")) {
            switch (t) {
                case "morze":
                    return Place.SEA;
                case "jezioro":
                    return Place.LAKE;
                case "góry":
                case "gory":
                    return Place.MOUNTAINS;
                default:
                    throw new IllegalArgumentException("Nieznane miejsce PL: " + txt);
            }
        }else if (tag.startsWith("en")){
            switch (t){
                case "sea":
                    return Place.SEA;
                case "lake":
                    return Place.LAKE;
                case "mountains":
                    return Place.MOUNTAINS;
                default:
                    throw new IllegalArgumentException("Unknown place EN: " + txt);
            }
        }
        throw new IllegalArgumentException("Unsupported partner locale: " + partnerloc);
    }

    private static Locale parseLocale(String s) {
        String[] p = s.split("_");
        return (p.length == 2) ? new Locale(p[0], p[1]) : new Locale(s);
    }

    private static String parseCountryNameToIso(String countryNameInPartnerLang, Locale partnerLoc) {
        for (String iso : Locale.getISOCountries()) {
            Locale tmp = new Locale("", iso);
            if (tmp.getDisplayCountry(partnerLoc).equalsIgnoreCase(countryNameInPartnerLang.trim())) {
                return iso;
            }
        }
        return null;
    }

    private static BigDecimal parsePrice(String priceText, Locale partnerLoc){
        NumberFormat nf = NumberFormat.getNumberInstance(partnerLoc);
        nf.setGroupingUsed(true);
        try {
            Number n = nf.parse(priceText.trim());
            return new BigDecimal(n.toString());
        } catch (ParseException e) {
            throw new IllegalArgumentException("Zła cena: " + priceText, e);
        }

    }

    public List<String> getOffersDescriptionsList(String locale, String dateFormat) {
        Locale clientloc = parseLocale(locale);

        ResourceBundle resourceBundle = ResourceBundle.getBundle("travelResource", clientloc);
        DateTimeFormatter dft = DateTimeFormatter.ofPattern(dateFormat,clientloc);
        NumberFormat nf = NumberFormat.getNumberInstance(clientloc);
        nf.setMaximumFractionDigits(1);

        List<String> out = new ArrayList<>();
        for (Offer o : offers) {
            String price = nf.format(o.price);
            String place = resourceBundle.getString("place." + o.placeText);
            String country = new Locale("", o.countryIso).getDisplayCountry(clientloc);
            out.add(country + " " +  o.dateFrom.format(dft) + " " +  o.dateTo.format(dft)+ " " + place + " " + price + " " + o.currency);
        }
        return out;


    }

    public List<Offer> getOffers() {
        return offers;
    }

    enum Place {SEA, LAKE, MOUNTAINS}
    public static class Offer {
        public final String partnerLocaleText; // np. "pl_PL"
        public final String countryIso;      // np. "Włochy"
        public final LocalDate dateFrom;
        public final LocalDate dateTo;
        public final Place placeText;         // np. "morze" / "mountains"
        public final BigDecimal price;
        // np. "4000,10" / "5,400.20"
        public final String currency;          // np. "PLN"

        public Offer(String partnerLocaleText, String countryIso, LocalDate dateFrom, LocalDate dateTo, Place placeText, BigDecimal priceText, String currency) {
            this.partnerLocaleText = partnerLocaleText;
            this.countryIso = countryIso;
            this.dateFrom = dateFrom;
            this.dateTo = dateTo;
            this.placeText = placeText;
            this.price = priceText;
            this.currency = currency;
        }

    }
}

