package tn.unishop.partenaires;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tn.unishop.partenaires.http.HttpErreur;
import tn.unishop.partenaires.paiement.DemandePaiement;
import tn.unishop.partenaires.paiement.Paiement;
import tn.unishop.partenaires.paiement.PaiementService;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Service de paiement : règles de décision")
class PaiementServiceTest {
    private final PaiementService service = new PaiementService();

    @Test
    @DisplayName("Paiement autorisé, puis même référence → même transaction (idempotence)")
    void autoriseEtIdempotent() {
        Paiement p = service.payer(new DemandePaiement("CMD-1", new BigDecimal("218.70"), "CARTE_OK", "a@b.tn"));
        assertEquals("AUTORISE", p.statut());
        Paiement rejoue = service.payer(new DemandePaiement("CMD-1", new BigDecimal("218.70"), "CARTE_OK", "a@b.tn"));
        assertEquals(p.transactionId(), rejoue.transactionId());
        assertEquals(1, service.lister().size());
    }

    @Test
    @DisplayName("Carte refusée et plafond dépassé → REFUSE avec motif")
    void refus() {
        Paiement carte = service.payer(new DemandePaiement("CMD-2", BigDecimal.TEN, "CARTE_REFUSEE", "a@b.tn"));
        assertEquals("REFUSE", carte.statut());
        Paiement plafond = service.payer(new DemandePaiement("CMD-3", new BigDecimal("10000.01"), "CARTE_OK", "a@b.tn"));
        assertEquals("REFUSE", plafond.statut());
        assertEquals(true, plafond.motif().contains("Plafond"));
    }

    @Test
    @DisplayName("Remboursement : autorisé → REMBOURSE (idempotent) ; refusé → 409 ; inconnu → 404")
    void remboursement() {
        Paiement p = service.payer(new DemandePaiement("CMD-4", BigDecimal.ONE, "CARTE_OK", "a@b.tn"));
        assertEquals("REMBOURSE", service.rembourser(p.transactionId()).statut());
        assertEquals("REMBOURSE", service.rembourser(p.transactionId()).statut());
        Paiement refuse = service.payer(new DemandePaiement("CMD-5", BigDecimal.ONE, "CARTE_REFUSEE", "a@b.tn"));
        assertEquals(409, assertThrows(HttpErreur.class, () -> service.rembourser(refuse.transactionId())).status());
        assertEquals(404, assertThrows(HttpErreur.class, () -> service.rembourser("PAY-X")).status());
    }

    @Test
    @DisplayName("Données invalides → 400")
    void validation() {
        assertEquals(400, assertThrows(HttpErreur.class,
                () -> service.payer(new DemandePaiement("", BigDecimal.ONE, "CARTE_OK", null))).status());
        assertEquals(400, assertThrows(HttpErreur.class,
                () -> service.payer(new DemandePaiement("R", BigDecimal.ZERO, "CARTE_OK", null))).status());
    }
}
