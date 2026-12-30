package ma.emsi.dentagest.service;

import ma.emsi.dentagest.exception.RendezVousChevauchementException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.StatutRendezVous;
import ma.emsi.dentagest.util.DatabaseConnection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Suite de tests unitaires JUnit 5 pour {@link AgendaService}.
 * Vérifie la détection des chevauchements d'agenda et la structuration Map<LocalDate, List<RendezVous>>.
 */
class AgendaServiceTest {

    private AgendaService agendaService;

    @BeforeEach
    void setUp() {
        DatabaseConnection.useTestDatabaseAndReset();
        agendaService = new AgendaService();
    }

    @Test
    @DisplayName("Modélisation de l'agenda d'un dentiste sous forme Map<LocalDate, List<RendezVous>>")
    void testConstruireAgendaDentisteMap() {
        Map<LocalDate, List<RendezVous>> agendaDrAdam = agendaService.construireAgendaDentiste(2);

        assertNotNull(agendaDrAdam, "L'agenda ne doit pas être nul");
        assertFalse(agendaDrAdam.isEmpty(), "L'agenda du Dr. Adam doit contenir des dates");
        assertTrue(agendaDrAdam.containsKey(LocalDate.now()),
                "L'agenda doit contenir les rendez-vous prévus aujourd'hui");

        List<RendezVous> rdvsAujourdhui = agendaDrAdam.get(LocalDate.now());
        assertEquals(3, rdvsAujourdhui.size(), "Le Dr. Adam a 3 rendez-vous programmés aujourd'hui");
    }

    @Test
    @DisplayName("Détection de chevauchement horaire : lève RendezVousChevauchementException")
    void testPlanifierRendezVousChevauchement() {
        // Dr Adam (id=2) a déjà un RDV demain de 11:30 à 12:15
        LocalDateTime creneauEnConflit = LocalDate.now().plusDays(1).atTime(11, 45);
        RendezVous rdvConflit = new RendezVous(
                null, 1, 2, creneauEnConflit, 30,
                "Consultation en conflit horaire", StatutRendezVous.PLANIFIE, "Test conflit"
        );

        assertThrows(RendezVousChevauchementException.class,
                () -> agendaService.planifierRendezVous(rdvConflit),
                "Un créneau qui chevauche 11:30-12:15 doit lever RendezVousChevauchementException");
    }

    @Test
    @DisplayName("Planification valide d'un rendez-vous sur un créneau libre")
    void testPlanifierRendezVousValide() throws RendezVousChevauchementException, ValidationException {
        LocalDateTime creneauLibre = LocalDate.now().atTime(16, 30);
        RendezVous rdvValide = new RendezVous(
                null, 3, 2, creneauLibre, 30,
                "Contrôle annuel", StatutRendezVous.PLANIFIE, "Créneau disponible"
        );

        RendezVous cree = agendaService.planifierRendezVous(rdvValide);
        assertNotNull(cree.getId());
        assertEquals(4, agendaService.obtenirRendezVousDuJour(2).size());
    }
}
