package com.ebankdb.servlet;

import com.ebankdb.config.DBConnection;
import com.ebankdb.dao.EmployeeDAO;
import com.ebankdb.dao.ManagerDAO;
import com.ebankdb.model.Manager;
import com.ebankdb.model.User;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@WebServlet("/updateManagerProfile")
public class UpdateManagerProfileServlet extends HttpServlet {

    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession();
        User user = (User) session.getAttribute("user");

        if (user == null) {
            response.sendRedirect("login.jsp");
            return;
        }

        String name = request.getParameter("name");
        String email = request.getParameter("email");
        String phone = request.getParameter("phone");
        int branchId = Integer.parseInt(request.getParameter("branchId"));

        // VALIDATIONS
        if (name == null || !name.matches("[a-zA-Z ]+")) {
            error(request, response, "Invalid name");
            return;
        }

        if (phone == null || !phone.matches("\\d{10}")) {
            error(request, response, "Invalid phone");
            return;
        }

        if (email == null || !email.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
            error(request, response, "Invalid email");
            return;
        }

        ManagerDAO managerDAO = new ManagerDAO();

        // Update manager profile
        boolean updated = managerDAO.updateManagerProfile(user.getUserId(), name, email, phone, branchId);

        if (updated) {
            // IMPORTANT: Fetch the updated manager from database and update session
            Manager updatedManager = managerDAO.getManagerByUserId(user.getUserId());
            session.setAttribute("manager", updatedManager);

            // Also update employee in session
            EmployeeDAO employeeDAO = new EmployeeDAO();
            session.setAttribute("employee", employeeDAO.getEmployeeByUserId(user.getUserId()));

            request.setAttribute("success", "Profile updated successfully");
        } else {
            request.setAttribute("error", "Error updating profile");
        }

        // Reload updated profile for the form
        Map<String, Object> profile = getEmployeeWithManagerDetails(user.getUserId());
        request.setAttribute("profile", profile);

        // Load branches
        List<Map<String, Object>> branches = loadBranches();
        request.setAttribute("branches", branches);

        request.getRequestDispatcher("manager/editProfile.jsp").forward(request, response);
    }

    private void error(HttpServletRequest request, HttpServletResponse response, String msg)
            throws ServletException, IOException {

        HttpSession session = request.getSession();
        User user = (User) session.getAttribute("user");

        Map<String, Object> profile = getEmployeeWithManagerDetails(user.getUserId());
        request.setAttribute("profile", profile);
        request.setAttribute("error", msg);

        List<Map<String, Object>> branches = loadBranches();
        request.setAttribute("branches", branches);

        request.getRequestDispatcher("manager/editProfile.jsp").forward(request, response);
    }

    private Map<String, Object> getEmployeeWithManagerDetails(int userId) {
        Map<String, Object> profile = new HashMap<>();
        try {
            Connection conn = DBConnection.getConnection();
            String sql = """
                SELECT e.employee_id, e.user_id, e.branch_id, e.name, e.designation, e.hire_date,
                       b.branch_name,
                       m.email, m.phone_no,
                       CASE WHEN m.employee_id IS NOT NULL THEN true ELSE false END as is_manager
                FROM Employee e
                LEFT JOIN Branch b ON e.branch_id = b.branch_id
                LEFT JOIN Manager m ON e.employee_id = m.employee_id
                WHERE e.user_id = ?
            """;
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                profile.put("employee_id", rs.getInt("employee_id"));
                profile.put("user_id", rs.getInt("user_id"));
                profile.put("branch_id", rs.getInt("branch_id"));
                profile.put("branch_name", rs.getString("branch_name"));
                profile.put("name", rs.getString("name"));
                profile.put("designation", rs.getString("designation"));
                profile.put("hire_date", rs.getDate("hire_date"));
                profile.put("is_manager", rs.getBoolean("is_manager"));

                if (rs.getBoolean("is_manager")) {
                    profile.put("email", rs.getString("email") != null ? rs.getString("email") : "");
                    profile.put("phone_no", rs.getString("phone_no") != null ? rs.getString("phone_no") : "");
                } else {
                    profile.put("email", "");
                    profile.put("phone_no", "");
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return profile;
    }

    private List<Map<String, Object>> loadBranches() {
        List<Map<String, Object>> branches = new ArrayList<>();
        try {
            Connection conn = DBConnection.getConnection();
            String sql = "SELECT branch_id, branch_name FROM Branch";
            PreparedStatement ps = conn.prepareStatement(sql);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Map<String, Object> b = new HashMap<>();
                b.put("branch_id", rs.getInt("branch_id"));
                b.put("branch_name", rs.getString("branch_name"));
                branches.add(b);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return branches;
    }
}