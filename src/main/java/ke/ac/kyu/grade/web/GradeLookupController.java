package ke.ac.kyu.grade.web;

import ke.ac.kyu.grade.api.GradeException;
import ke.ac.kyu.grade.client.RetryingProxy;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import jakarta.validation.Valid;
import java.rmi.RemoteException;

@Controller
public class GradeLookupController {
    private final RetryingProxy gradeService;

    public GradeLookupController(RetryingProxy gradeService) {
        this.gradeService = gradeService;
    }

    @GetMapping("/grades")
    public String showForm(Model model) {
        model.addAttribute("form", new GradeLookupForm());
        return "grades";
    }

    @PostMapping("/grades/lookup")
    public String lookup(@Valid @ModelAttribute("form") GradeLookupForm form,
                         BindingResult bindingResult,
                         Model model) {
        if (bindingResult.hasErrors()) {
            return "grades";
        }

        form.setStudentId(form.getStudentId().trim());
        form.setUnitCode(form.getUnitCode().trim());
        try {
            model.addAttribute("mark", gradeService.getMark(form.getStudentId(), form.getUnitCode()));
        } catch (GradeException e) {
            model.addAttribute("lookupError", e.getMessage());
        } catch (RemoteException e) {
            model.addAttribute("lookupError",
                    "The grade service is unavailable. Start the local RMI registry and grade server, then try again.");
        }
        return "grades";
    }
}
