package com.auraprive.servlet;

import com.auraprive.dao.EventDAO;
import com.auraprive.dao.UserDAO;
import com.auraprive.exception.ExclusiveAccessException;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Multi-role authentication and account lifecycle controller for Apache Tomcat 9.
 * <p>
 * Handles persistent user login with brute-force lockout feedback, Client/Vendor
 * self-registration, verified passcode rotation, session fixation protection,
 * and clean session termination via {@code /auth}.
 * </p>
 */
@WebServlet("/auth")
public class AuthServlet extends HttpServlet {

    private final EventDAO eventDAO = new EventDAO();

    /**
     * Handles {@code GET /auth} requests for explicit logout ({@code ?action=logout}) or
     * redirects active sessions straight to {@code /events}.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String action = request.getParameter("action");
        if ("logout".equalsIgnoreCase(action)) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            response.sendRedirect(request.getContextPath() + "/login.jsp?msg=Session+signed+out+cleanly.");
        } else {
            HttpSession existing = request.getSession(false);
            if (existing != null && existing.getAttribute("userRole") != null) {
                response.sendRedirect(request.getContextPath() + "/events");
            } else {
                response.sendRedirect(request.getContextPath() + "/login.jsp");
            }
        }
    }

    /**
     * Processes {@code POST /auth} form submissions for {@code login}, {@code signup},
     * {@code password} updates, and {@code logout}.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String action = request.getParameter("action");
        if (action == null || action.trim().isEmpty()) {
            action = "login";
        }

        if ("logout".equalsIgnoreCase(action)) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            response.sendRedirect(request.getContextPath() + "/login.jsp?msg=Session+signed+out+cleanly.");
            return;
        }

        String email = request.getParameter("email");
        String password = request.getParameter("password");

        try {
            if ("signup".equalsIgnoreCase(action)) {
                String role = request.getParameter("role");
                String fullName = request.getParameter("fullName");
                String tier = request.getParameter("tier");
                EventDAO.UserAccount created = eventDAO.registerNewUser(email, password, role, fullName, tier);
                establishSession(request, response, created);
           } else if ("password".equalsIgnoreCase(action) || "resetPassword".equalsIgnoreCase(action)) {
                String currentPass = request.getParameter("oldPassword");
                if (currentPass == null || currentPass.isEmpty()) {
                    currentPass = password;
                }
                String newPassword = request.getParameter("newPassword");
                eventDAO.updateUserPassword(email, currentPass, newPassword);
                String encoded = URLEncoder.encode("Passcode updated and saved permanently.", StandardCharsets.UTF_8.name());
                response.sendRedirect(request.getContextPath() + "/login.jsp?msg=" + encoded);
            } else {
                if (UserDAO.isAccountLocked(email)) {
                    redirectLockout(request, response, email);
                    return;
                }
                EventDAO.UserAccount user = eventDAO.authenticateUser(email, password);
                if (user != null) {
                    establishSession(request, response, user);
                } else if (UserDAO.isAccountLocked(email)) {
                    redirectLockout(request, response, email);
                } else {
                    String encoded = URLEncoder.encode("Invalid credentials or passcode.", StandardCharsets.UTF_8.name());
                    response.sendRedirect(request.getContextPath() + "/login.jsp?error=" + encoded);
                }
            }
        } catch (ExclusiveAccessException e) {
            String encoded = URLEncoder.encode(e.getMessage(), StandardCharsets.UTF_8.name());
            response.sendRedirect(request.getContextPath() + "/login.jsp?error=" + encoded);
        }
    }

    private void redirectLockout(HttpServletRequest request, HttpServletResponse response, String email)
            throws IOException {
        long mins = UserDAO.getRemainingLockoutMinutes(email);
        String msg = "Account locked, try again in " + mins + (mins == 1 ? " minute." : " minutes.");
        String encoded = URLEncoder.encode(msg, StandardCharsets.UTF_8.name());
        response.sendRedirect(request.getContextPath() + "/login.jsp?error=" + encoded);
    }

    private void establishSession(HttpServletRequest request, HttpServletResponse response, EventDAO.UserAccount user)
            throws IOException {
        HttpSession oldSession = request.getSession(false);
        if (oldSession != null) {
            oldSession.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setMaxInactiveInterval(30 * 60);
        session.setAttribute("userEmail", user.email);
        session.setAttribute("userRole", user.role);
        session.setAttribute("userName", user.displayName);
        session.setAttribute("clientId", user.clientId);
        response.sendRedirect(request.getContextPath() + "/events");
    }
}