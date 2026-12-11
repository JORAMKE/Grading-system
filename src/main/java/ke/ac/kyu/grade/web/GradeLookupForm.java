package ke.ac.kyu.grade.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class GradeLookupForm {
    @NotBlank(message = "Student ID is required")
    @Size(max = 64, message = "Student ID must be at most 64 characters")
    private String studentId;

    @NotBlank(message = "Unit code is required")
    @Size(max = 64, message = "Unit code must be at most 64 characters")
    private String unitCode;

    public String getStudentId() {
        return studentId;
    }

    public void setStudentId(String studentId) {
        this.studentId = studentId;
    }

    public String getUnitCode() {
        return unitCode;
    }

    public void setUnitCode(String unitCode) {
        this.unitCode = unitCode;
    }
}
