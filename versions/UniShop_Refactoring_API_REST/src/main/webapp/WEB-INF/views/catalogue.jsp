<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="titre" value="Catalogue"/>
<%@ include file="fragments/entete.jspf" %>
<h1>Catalogue des produits</h1>
<form class="search" action="${ctx}/recherche" method="get">
  <label for="q">Rechercher un produit</label>
  <input id="q" name="q" placeholder="Nom ou catégorie">
  <button type="submit">Rechercher</button>
</form>
<c:if test="${not empty categories}">
  <p>Catégories :
    <c:forEach var="cat" items="${categories}">
      <c:url var="lienCat" value="/recherche"><c:param name="q" value="${cat}"/></c:url>
      <a href="${lienCat}"><c:out value="${cat}"/></a>
    </c:forEach>
  </p>
</c:if>
<%@ include file="fragments/listeProduits.jspf" %>
<c:if test="${empty produits}"><p>Aucun produit dans le catalogue.</p></c:if>
<%@ include file="fragments/pied.jspf" %>
