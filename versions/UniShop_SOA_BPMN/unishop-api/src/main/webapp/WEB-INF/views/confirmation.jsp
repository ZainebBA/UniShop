<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="titre" value="Confirmation"/>
<%@ include file="fragments/entete.jspf" %>
<section class="detail">
  <h1>Commande enregistrée</h1>
  <p>Merci <strong><c:out value="${commande.client.nom}"/></strong>, votre commande a été enregistrée.</p>
  <p>Numéro de commande : <strong>#<c:out value="${commande.id}"/></strong> — statut : <c:out value="${commande.statut}"/></p>
  <table class="lignes">
    <thead><tr><th>Produit</th><th>Quantité</th><th>Prix unitaire</th><th>Sous-total</th></tr></thead>
    <tbody>
      <c:forEach var="l" items="${commande.lignes}">
        <tr>
          <td><c:out value="${l.produitNom}"/></td>
          <td><c:out value="${l.quantite}"/></td>
          <td><c:out value="${l.prixUnitaire}"/> TND</td>
          <td><c:out value="${l.sousTotal}"/> TND</td>
        </tr>
      </c:forEach>
    </tbody>
  </table>
  <p class="price">Total : <c:out value="${commande.montantTotal}"/> TND</p>
  <p>Le stock a été mis à jour. La commande est aussi consultable via l'API :
     <a href="${ctx}/api/commandes/${commande.id}">/api/commandes/<c:out value="${commande.id}"/></a></p>
  <a class="button" href="${ctx}/produits">Retour au catalogue</a>
</section>
<%@ include file="fragments/pied.jspf" %>
