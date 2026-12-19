<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="titre" value="Commander"/>
<%@ include file="fragments/entete.jspf" %>
<h1>Passer une commande</h1>
<c:if test="${not empty erreur}"><div class="error"><c:out value="${erreur}"/></div></c:if>
<c:if test="${not empty produit}">
  <section class="detail">
    <h2><c:out value="${produit.nom}"/></h2>
    <p>Prix unitaire : <strong><c:out value="${produit.prix}"/> TND</strong></p>
    <p>Stock : <c:out value="${produit.stock}"/></p>
    <form action="${ctx}/commande" method="post">
      <input type="hidden" name="produitId" value="${produit.id}">
      <label for="nom">Nom complet</label>
      <input id="nom" name="nom" required maxlength="120" value="<c:out value='${saisieNom}'/>">
      <label for="email">E-mail</label>
      <input id="email" name="email" type="email" required maxlength="180" value="<c:out value='${saisieEmail}'/>">
      <label for="quantite">Quantité</label>
      <input id="quantite" name="quantite" type="number" min="1" max="${produit.stock}"
             value="<c:out value='${empty saisieQuantite ? 1 : saisieQuantite}'/>" required>
      <button type="submit">Confirmer la commande</button>
    </form>
  </section>
</c:if>
<%@ include file="fragments/pied.jspf" %>
