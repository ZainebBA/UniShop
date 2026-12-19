<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" isErrorPage="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="titre" value="Erreur"/>
<%@ include file="fragments/entete.jspf" %>
<c:set var="code" value="${requestScope['jakarta.servlet.error.status_code']}"/>
<section class="detail">
  <h1>Erreur <c:out value="${code}"/></h1>
  <c:choose>
    <c:when test="${code == 404}"><p>La page ou la ressource demandée est introuvable.</p></c:when>
    <c:when test="${code == 400}"><p>La requête est invalide.</p></c:when>
    <c:otherwise><p>Une erreur inattendue est survenue. Veuillez réessayer plus tard.</p></c:otherwise>
  </c:choose>
  <c:if test="${code != 500 and not empty requestScope['jakarta.servlet.error.message']}">
    <p><c:out value="${requestScope['jakarta.servlet.error.message']}"/></p>
  </c:if>
  <a class="button" href="${ctx}/produits">Retour au catalogue</a>
</section>
<%@ include file="fragments/pied.jspf" %>
