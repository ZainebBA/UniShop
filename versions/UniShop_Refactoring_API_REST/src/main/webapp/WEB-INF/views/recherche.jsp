<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="titre" value="Recherche"/>
<%@ include file="fragments/entete.jspf" %>
<h1>Résultats de recherche</h1>
<form class="search" action="${ctx}/recherche" method="get">
  <label for="q">Nom ou catégorie</label>
  <input id="q" name="q" value="<c:out value='${terme}'/>" placeholder="Rechercher">
  <button type="submit">Rechercher</button>
</form>
<p>Résultats pour : <strong><c:out value="${terme}"/></strong></p>
<%@ include file="fragments/listeProduits.jspf" %>
<c:if test="${empty produits}"><p>Aucun résultat.</p></c:if>
<%@ include file="fragments/pied.jspf" %>
