<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="titre" value="Détail produit"/>
<%@ include file="fragments/entete.jspf" %>
<a href="${ctx}/produits">← Retour au catalogue</a>
<section class="detail">
  <span class="category"><c:out value="${produit.categorie}"/></span>
  <h1><c:out value="${produit.nom}"/></h1>
  <p><c:out value="${produit.description}"/></p>
  <p class="price"><c:out value="${produit.prix}"/> TND</p>
  <p>Stock disponible : <c:out value="${produit.stock}"/></p>
  <c:choose>
    <c:when test="${produit.stock gt 0}">
      <a class="button" href="${ctx}/commande?id=${produit.id}">Commander</a>
    </c:when>
    <c:otherwise><p>Produit indisponible.</p></c:otherwise>
  </c:choose>
</section>
<%@ include file="fragments/pied.jspf" %>
