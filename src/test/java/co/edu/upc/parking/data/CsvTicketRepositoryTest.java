package co.edu.upc.parking.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.edu.upc.parking.entities.TicketStatus;
import co.edu.upc.parking.entities.ClosingSummary;
import co.edu.upc.parking.entities.Ticket;
import co.edu.upc.parking.entities.VehicleType;
import co.edu.upc.parking.services.FareCalculator;
import co.edu.upc.parking.services.ParkingService;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CsvTicketRepositoryTest {

    @TempDir
    Path folder;

    private void writeFile(String name, String text) throws IOException {
        Files.writeString(folder.resolve(name), text, StandardCharsets.UTF_8);
    }

    private static LocalDateTime t(int day, int time, int min) {
        return LocalDateTime.of(2026, 12, day, time, min);
    }

    @Test
    void createsFolderAndFileWhenOpenedEmpty() throws IOException {
        Path data = folder.resolve("nueva/datos");
        ParkingService s = new ParkingService(new CsvTicketRepository(data), new FareCalculator());
        assertTrue(s.vehiclesInside().isEmpty());
        assertTrue(Files.isDirectory(data));
        assertTrue(Files.readString(data.resolve("tickets.csv"), StandardCharsets.UTF_8)
                .contains(CsvTicketRepository.HEADER));
    }

    @Test
    void loadsWithCommentsBlankLinesAndOneDamagedLine() throws IOException {
        writeFile("tickets.csv", "# comentario antes\n\n" + CsvTicketRepository.HEADER + "\n"
                + "T-0001;ABC123;CARRO;N;04/12/2026 07:30;04/12/2026 09:10;0.0;8400;CERRADO\n"
                + "# comentario en medio\n"
                + "\n"
                + "T-0007;ABC;CARRO;N;04/12/2026 07:30;-;-;-;ACTIVO\n"
                + "T-0002;XYZ12D;MOTO;S;04/12/2026 23:00;-;-;-;ACTIVO\n"
                + "T-0003;JKL456;CAMIONETA;N;04/12/2026 08:00;04/12/2026 08:05;0.0;0;ANULADO\n");
        CsvTicketRepository repo = new CsvTicketRepository(folder);
        LoadedTickets c = repo.load();

        assertEquals(3, c.tickets().size());
        assertTrue(c.needsRewrite());
        assertEquals(7, c.lastNumber()); // the damaged line also used up T-0007
        assertTrue(c.tickets().get(1).vehicle().isElectric());
        assertEquals(TicketStatus.CANCELLED, c.tickets().get(2).status());

        List<String> log = Files.readAllLines(folder.resolve("errores.log"), StandardCharsets.UTF_8);
        assertEquals(1, log.size());
        assertTrue(log.get(0).matches("\\[\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}\\] tickets\\.csv línea 7: .+"), log.get(0));
    }

    @Test
    void fullSaveAndReloadCycleKeepsEverything() {
        CsvTicketRepository repo = new CsvTicketRepository(folder);
        ParkingService s = new ParkingService(repo, new FareCalculator());
        s.registerEntry("ABC123", VehicleType.CAR, true, t(5, 10, 0));
        s.registerEntry("XYZ12D", VehicleType.MOTORCYCLE, true, t(5, 11, 0));
        s.registerExit("ABC123", t(5, 12, 15), "12.5");

        ParkingService reopened = new ParkingService(new CsvTicketRepository(folder), new FareCalculator());
        assertEquals(1, reopened.vehiclesInside().size());
        Ticket motorcycle = reopened.vehiclesInside().get(0);
        assertEquals("XYZ12D", motorcycle.vehicle().plate().value());
        assertTrue(motorcycle.vehicle().isElectric());
        assertEquals(24, reopened.freeMotorcycleSpots());
        assertEquals("T-0003", reopened.registerEntry("QQQ111", VehicleType.CAR, false, t(5, 13, 0)).id());
    }

    @Test
    void writesKwhWithDotAndExactFormat() throws IOException {
        CsvTicketRepository repo = new CsvTicketRepository(folder);
        ParkingService s = new ParkingService(repo, new FareCalculator());
        s.registerEntry("ABC123", VehicleType.CAR, true, t(5, 10, 0));
        s.registerExit("ABC123", t(5, 12, 15), "12,5");
        String csv = Files.readString(folder.resolve("tickets.csv"), StandardCharsets.UTF_8);
        assertTrue(csv.contains("T-0001;ABC123;CARRO;S;05/12/2026 10:00;05/12/2026 12:15;12.5;16650;CERRADO"), csv);
        assertTrue(csv.contains(CsvTicketRepository.HEADER));
    }

    @Test
    void invalidHeaderRenamesWarnsAndDoesNotResetSequence() throws IOException {
        writeFile("tickets.csv", "ID;PLACA;TIPO\nT-0009;ABC123;CARRO;N;04/12/2026 07:30;-;-;-;ACTIVO\n");
        ParkingService s = new ParkingService(new CsvTicketRepository(folder), new FareCalculator());

        assertEquals(1, s.loadNotices().size());
        assertTrue(s.vehiclesInside().isEmpty());
        assertTrue(Files.readString(folder.resolve("tickets.csv"), StandardCharsets.UTF_8)
                .contains(CsvTicketRepository.HEADER), "debe existir un tickets.csv nuevo con encabezado");
        try (Stream<Path> files = Files.list(folder)) {
            assertTrue(files.anyMatch(p -> p.getFileName().toString().matches("tickets_invalido_\\d{14}\\.csv")));
        }
        assertEquals("T-0010", s.registerEntry("ABC123", VehicleType.CAR, false, t(5, 8, 0)).id());

        // and after reopening (with the backup and the new file) it still does not repeat
        ParkingService other = new ParkingService(new CsvTicketRepository(folder), new FareCalculator());
        assertEquals("T-0011", other.registerEntry("QQQ111", VehicleType.CAR, false, t(5, 9, 0)).id());
    }

    @Test
    void fileWithOnlyCommentsIsTreatedAsNew() throws IOException {
        writeFile("tickets.csv", "# nada todavía\n\n");
        LoadedTickets c = new CsvTicketRepository(folder).load();
        assertTrue(c.notices().isEmpty());
        assertTrue(Files.exists(folder.resolve("tickets.csv")));
    }

    @Test
    void sequenceSurvivesEvenIfLineIsFullyDamaged() throws IOException {
        CsvTicketRepository repo = new CsvTicketRepository(folder);
        ParkingService s = new ParkingService(repo, new FareCalculator());
        s.registerEntry("ABC123", VehicleType.CAR, false, t(5, 8, 0));
        s.registerEntry("QQQ111", VehicleType.CAR, false, t(5, 8, 0));
        s.cancel("QQQ111", t(5, 8, 1));
        // the last line of the file is deleted by hand
        Path file = folder.resolve("tickets.csv");
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        Files.write(file, lines.subList(0, lines.size() - 1), StandardCharsets.UTF_8);
        ParkingService other = new ParkingService(new CsvTicketRepository(folder), new FareCalculator());
        assertEquals("T-0003", other.registerEntry("WWW222", VehicleType.CAR, false, t(5, 9, 0)).id());
    }

    @Test
    void rejectsActiveDuplicatesAndBOM() throws IOException {
        writeFile("tickets.csv", "﻿" + CsvTicketRepository.HEADER + "\r\n"
                + "T-0001;ABC123;CARRO;N;04/12/2026 07:30;-;-;-;ACTIVO\r\n"
                + "T-0002;ABC123;CARRO;N;04/12/2026 08:30;-;-;-;ACTIVO\r\n");
        LoadedTickets c = new CsvTicketRepository(folder).load();
        assertEquals(1, c.tickets().size());
        assertTrue(c.needsRewrite());
    }

    @Test
    void closingHasExactFormat() throws IOException {
        ClosingSummary r = new ClosingSummary(LocalDate.of(2026, 12, 5), 1, 16650, 0, 0, 1, 1350,
                new BigDecimal("12.5"), 11250);
        new CsvTicketRepository(folder).saveClosing(r);
        String expected = "CIERRE;05/12/2026\nCARRO;1;16650\nCAMIONETA;0;0\nMOTO;1;1350\nENERGIA;12.5;11250\nTOTAL;2;18000\n";
        assertEquals(expected, Files.readString(folder.resolve("cierre_2026-12-05.txt"), StandardCharsets.UTF_8));
        assertFalse(Files.exists(folder.resolve("cierre_2026-12-05.txt.tmp")));
    }
}
