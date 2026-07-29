<%@ taglib prefix="props" tagdir="/WEB-INF/tags/props" %>
<%@ taglib prefix="l" tagdir="/WEB-INF/tags/layout" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="forms" tagdir="/WEB-INF/tags/forms" %>
<%@include file="/include.jsp"%>

<style type="text/css">
    /* Self contained so the tab does not depend on TeamCity's internal icon and
       table classes, which have changed between versions. */
    .tb-header { display: flex; align-items: center; gap: 10px; margin-bottom: 4px; }
    .tb-header img { width: 32px; height: 24px; }
    .tb-header h2 { margin: 0; font-size: 18px; line-height: 1.2; }
    .tb-build { color: #6b7280; font-size: 12px; margin: 0 0 16px 42px; }
    .tb-build code { background: #f3f4f6; padding: 1px 5px; border-radius: 3px; }

    table.tb-tests { border-collapse: collapse; width: 100%; max-width: 1100px; }
    table.tb-tests th { text-align: left; font-weight: 600; font-size: 12px;
        text-transform: uppercase; letter-spacing: .04em; color: #6b7280;
        border-bottom: 1px solid #e5e7eb; padding: 6px 12px 6px 0; }
    table.tb-tests td { padding: 8px 12px 8px 0; border-bottom: 1px solid #f3f4f6;
        vertical-align: middle; }
    table.tb-tests tr:hover td { background: #fafafa; }

    .tb-status { font-weight: 600; white-space: nowrap; }
    .tb-status-passed { color: #1a7f37; }
    .tb-status-failed { color: #cf222e; }

    .tb-env { display: flex; align-items: center; gap: 8px; white-space: nowrap; }
    /* object-fit keeps non-square icons (android.svg is 266x150) undistorted */
    .tb-env img { width: 18px; height: 18px; flex: none; object-fit: contain; }
    .tb-duration { color: #6b7280; white-space: nowrap; }
    .tb-empty { color: #6b7280; }
</style>

<div class="tb-header">
    <img src="${fn:escapeXml(pluginResourcesPath)}logo-head.png" alt="TestingBot" />
    <h2>Test Results</h2>
</div>
<c:if test="${not empty buildName}">
    <p class="tb-build">Build <code><c:out value="${buildName}"/></code></p>
</c:if>

<c:if test="${not empty tests}">
    <table class="tb-tests">
        <thead>
            <tr>
                <th>Status</th>
                <th>Test name</th>
                <th>Test environment</th>
                <th>Duration</th>
            </tr>
        </thead>
        <tbody>
            <c:forEach items="${tests}" var="test">
                <tr>
                    <td>
                        <c:choose>
                            <c:when test="${test.success}">
                                <span class="tb-status tb-status-passed">&#10003; Passed</span>
                            </c:when>
                            <c:otherwise>
                                <span class="tb-status tb-status-failed">&#10007; Failed</span>
                            </c:otherwise>
                        </c:choose>
                    </td>
                    <td>
                        <a href="${fn:escapeXml(tabUrl)}&amp;sessionId=${fn:escapeXml(test.sessionId)}">
                            <c:out value="${test.name}"/>
                        </a>
                    </td>
                    <td>
                        <span class="tb-env">
                            <img src="${fn:escapeXml(pluginResourcesPath)}environments/${fn:escapeXml(test.icon)}"
                                 alt="" />
                            <c:out value="${test.environment}"/>
                        </span>
                    </td>
                    <td class="tb-duration"><c:out value="${test.duration}"/></td>
                </tr>
            </c:forEach>
        </tbody>
     </table>
</c:if>
<c:if test="${empty tests and empty testUrl and empty error}">
    <p class="tb-empty">No TestingBot tests were reported for this build.</p>
</c:if>
<c:if test="${not empty testUrl}">
    <style type="text/css">
    #automate-result {
        width: 100%;
        min-height: 1400px;
        border: none;
    }
    </style>

    <iframe id="automate-result" src="${fn:escapeXml(testUrl)}" title="TestingBot test report" frameborder="0"></iframe>
</c:if>
<c:if test="${not empty error}">
    <h3><c:out value="${error}"/></h3>
</c:if>
