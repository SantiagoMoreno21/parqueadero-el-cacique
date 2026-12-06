package co.edu.upc.parking.data;

import co.edu.upc.parking.entities.TicketStatus;
import co.edu.upc.parking.entities.ClosingSummary;
import co.edu.upc.parking.entities.Ticket;
import co.edu.upc.parking.entities.VehicleType;
import co.edu.upc.parking.entities.Vehicle;
import co.edu.upc.parking.entities.exceptions.ParkingException;
import co.edu.upc.parking.entities.exceptions.PersistenceException;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Port implementation using text files in the {@code datos/} folder:
 * tickets.csv, errores.log and cierre_YYYY-MM-DD.txt (all UTF-8).
 */
public class CsvTicketRepository implements TicketRepositoryPort {

    public static final String HEADER = "ID;PLACA;TIPO;ELECTRICO;INGRESO;SALIDA;KWH;VALOR;ESTADO";

    private static final Pattern FULL_ID = Pattern.compile("T-\\d{4,9}");
    private static final Pattern ID_AT_START = Pattern.compile("^\\s*T-(\\d{1,9})(?=;|\\s|$)");
    private static final Pattern LAST_COMMENT = Pattern.compile("^#\\s*ultimo:\\s*T-(\\d{1,9})\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern KWH_CSV = Pattern.compile("\\d+\\.\\d");
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final DateTimeFormatter CLOSING_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Path folder;
    private final Path ticketsFile;
    private final Path errorsFile;

    public CsvTicketRepository(Path folder) {
        this.folder = folder;
        this.ticketsFile = folder.resolve("tickets.csv");
        this.errorsFile = folder.resolve("errores.log");
    }

    // ---------------------------------------------------------------- reading

    @Override
    public LoadedTickets load() {
        try {
            Files.createDirectories(folder);
            int last = highestSequenceInBackups();
            if (!Files.exists(ticketsFile)) {
                return new LoadedTickets(List.of(), last, List.of(), true); // new file: it is created with its header
            }
            String text = new String(Files.readAllBytes(ticketsFile), StandardCharsets.UTF_8);
            if (text.startsWith("﻿")) {
                text = text.substring(1);
            }
            String[] lines = text.split("\r?\n", -1);

            int headerIndex = -1;
            for (int i = 0; i < lines.length; i++) {
                String l = lines[i];
                last = Math.max(last, sequenceOf(l));
                if (headerIndex < 0 && !l.trim().isEmpty() && !l.startsWith("#")) {
                    headerIndex = i;
                }
            }
            if (headerIndex < 0) {
                return new LoadedTickets(List.of(), last, List.of(), true); // empty or comments only: new file
            }
            if (!HEADER.equals(lines[headerIndex])) {
                Path backup = backUpInvalidFile();
                String notice = "El encabezado de tickets.csv no es el esperado. El archivo se guardó como "
                        + backup.getFileName() + " y se empieza con uno nuevo.";
                return new LoadedTickets(List.of(), last, List.of(notice), true);
            }
            return readTickets(lines, headerIndex, last);
        } catch (IOException e) {
            throw new PersistenceException("No se pudo leer tickets.csv: " + e.getMessage(), e);
        }
    }

    private LoadedTickets readTickets(String[] lines, int headerIndex, int last) throws IOException {
        List<Ticket> tickets = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        Set<String> activePlates = new HashSet<>();
        int discarded = 0;
        for (int i = headerIndex + 1; i < lines.length; i++) {
            String line = lines[i];
            if (line.trim().isEmpty() || line.startsWith("#")) {
                continue;
            }
            try {
                Ticket t = parseLine(line);
                if (!ids.add(t.id())) {
                    throw new IllegalArgumentException("ID repetido " + t.id());
                }
                if (t.isActive() && !activePlates.add(t.vehicle().plate().value())) {
                    throw new IllegalArgumentException("la placa " + t.vehicle().plate() + " ya tiene otro registro ACTIVO");
                }
                tickets.add(t);
            } catch (IllegalArgumentException | ParkingException | DateTimeException | ArithmeticException e) {
                discarded++;
                logError(i + 1, e.getMessage());
            }
        }
        return new LoadedTickets(tickets, last, List.of(), discarded > 0);
    }

    /** Turns a file line into a ticket; throws an exception with the reason if the line is damaged. */
    private Ticket parseLine(String line) {
        String[] c = line.split(";", -1);
        if (c.length != 9) {
            throw new IllegalArgumentException("se esperaban 9 campos y hay " + c.length);
        }
        for (int i = 0; i < c.length; i++) {
            c[i] = c[i].trim();
        }
        String id = c[0];
        if (!FULL_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("ID inválido \"" + id + "\"");
        }
        VehicleType type;
        try {
            type = VehicleType.fromCsv(c[2]);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("TIPO inválido \"" + c[2] + "\"");
        }
        boolean electric = switch (c[3]) {
            case "S" -> true;
            case "N" -> false;
            default -> throw new IllegalArgumentException("ELECTRICO debe ser S o N, no \"" + c[3] + "\"");
        };
        Vehicle vehicle = Vehicle.create(type, c[1], electric);
        LocalDateTime entryTime = date(c[4], "INGRESO");
        TicketStatus status;
        try {
            status = TicketStatus.fromCsv(c[8]);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("ESTADO inválido \"" + c[8] + "\"");
        }
        switch (status) {
            case ACTIVE -> {
                if (!"-".equals(c[5]) || !"-".equals(c[6]) || !"-".equals(c[7])) {
                    throw new IllegalArgumentException("un registro ACTIVO debe tener - en SALIDA, KWH y VALOR");
                }
                return Ticket.restore(id, vehicle, entryTime, status, null, null, 0);
            }
            case CANCELLED -> {
                if (!"0.0".equals(c[6]) || !"0".equals(c[7])) {
                    throw new IllegalArgumentException("un registro ANULADO debe tener KWH 0.0 y VALOR 0");
                }
                return Ticket.restore(id, vehicle, entryTime, status, date(c[5], "SALIDA"), new BigDecimal("0.0"), 0);
            }
            default -> {
                if (!KWH_CSV.matcher(c[6]).matches()) {
                    throw new IllegalArgumentException("KWH inválido \"" + c[6] + "\" (un decimal con punto)");
                }
                BigDecimal kwh = new BigDecimal(c[6]);
                if (kwh.signum() > 0 && !vehicle.hasElectricDiscount()) {
                    throw new IllegalArgumentException("kWh en un vehículo que no es eléctrico");
                }
                long value;
                try {
                    value = Long.parseLong(c[7]);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("VALOR inválido \"" + c[7] + "\"");
                }
                if (value < 0) {
                    throw new IllegalArgumentException("VALOR negativo");
                }
                return Ticket.restore(id, vehicle, entryTime, status, date(c[5], "SALIDA"), kwh, value);
            }
        }
    }

    private static LocalDateTime date(String text, String field) {
        try {
            return LocalDateTime.parse(text, Ticket.DATE_FORMAT);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("fecha inválida en " + field + " \"" + text + "\"");
        }
    }

    /** Sequence number found in the line (data or the comment "# ultimo: T-00NN"), or 0. */
    private static int sequenceOf(String line) {
        Matcher m = LAST_COMMENT.matcher(line.trim());
        if (m.matches()) {
            return Integer.parseInt(m.group(1));
        }
        if (line.startsWith("#")) {
            return 0;
        }
        m = ID_AT_START.matcher(line);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private int highestSequenceInBackups() throws IOException {
        int highest = 0;
        try (Stream<Path> files = Files.list(folder)) {
            for (Path p : (Iterable<Path>) files::iterator) {
                String name = p.getFileName().toString();
                if (name.startsWith("tickets_invalido_") && name.endsWith(".csv")) {
                    String text = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                    for (String l : text.split("\r?\n", -1)) {
                        highest = Math.max(highest, sequenceOf(l.startsWith("﻿") ? l.substring(1) : l));
                    }
                }
            }
        }
        return highest;
    }

    private Path backUpInvalidFile() throws IOException {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        Path target = folder.resolve("tickets_invalido_" + timestamp + ".csv");
        int n = 1;
        while (Files.exists(target)) {
            target = folder.resolve("tickets_invalido_" + timestamp + "_" + n++ + ".csv");
        }
        Files.move(ticketsFile, target);
        return target;
    }

    private void logError(int lineNumber, String reason) throws IOException {
        String line = "[" + LocalDateTime.now().format(LOG_TIME) + "] tickets.csv línea " + lineNumber + ": " + reason + "\n";
        Files.write(errorsFile, line.getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    // -------------------------------------------------------------- writing

    @Override
    public void save(java.util.Collection<Ticket> tickets, int lastNumber) {
        StringBuilder sb = new StringBuilder();
        sb.append("# ultimo: T-").append(String.format("%04d", lastNumber)).append('\n');
        sb.append(HEADER).append('\n');
        for (Ticket t : tickets) {
            sb.append(t.toCsvLine()).append('\n');
        }
        writeAtomically(ticketsFile, sb.toString());
    }

    @Override
    public void saveClosing(ClosingSummary r) {
        String content = "CIERRE;" + r.date().format(CLOSING_DATE) + "\n"
                + "CARRO;" + r.carCount() + ";" + r.carValue() + "\n"
                + "CAMIONETA;" + r.pickupCount() + ";" + r.pickupValue() + "\n"
                + "MOTO;" + r.motorcycleCount() + ";" + r.motorcycleValue() + "\n"
                + "ENERGIA;" + r.totalKwh().setScale(1).toPlainString() + ";" + r.energyValue() + "\n"
                + "TOTAL;" + r.totalCount() + ";" + r.totalValue() + "\n";
        writeAtomically(folder.resolve("cierre_" + r.date().format(DateTimeFormatter.ISO_LOCAL_DATE) + ".txt"), content);
    }

    /** Writes to a temp file and then moves it: if the power fails midway, the previous file stays intact. */
    private void writeAtomically(Path target, String content) {
        try {
            Files.createDirectories(folder);
            Path temp = target.resolveSibling(target.getFileName() + ".tmp");
            Files.write(temp, content.getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new PersistenceException("No se pudo guardar " + target.getFileName() + ": " + e.getMessage(), e);
        }
    }
}
