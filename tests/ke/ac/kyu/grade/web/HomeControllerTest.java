package ke.ac.kyu.grade.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ke.ac.kyu.grade.client.RetryingProxy;

import java.rmi.RemoteException;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class HomeControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RetryingProxy gradeService;

    @Test
    void homePageIsServed() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(content().string(containsString("KYU Campus Grade")))
                .andExpect(content().string(containsString("Web app running")));
    }

    @Test
    void gradeLookupReturnsTheMarkFromTheRmiService() throws Exception {
        when(gradeService.getMark("KYU001", "SPC2401")).thenReturn(78);

        mockMvc.perform(post("/grades/lookup")
                        .param("studentId", "KYU001")
                        .param("unitCode", "SPC2401"))
                .andExpect(status().isOk())
                .andExpect(view().name("grades"))
                .andExpect(content().string(containsString("78")));

        verify(gradeService).getMark("KYU001", "SPC2401");
    }

    @Test
    void invalidLookupDoesNotCallTheRmiService() throws Exception {
        mockMvc.perform(post("/grades/lookup")
                        .param("studentId", " ")
                        .param("unitCode", "SPC2401"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Student ID is required")));

        verifyNoInteractions(gradeService);
    }

    @Test
    void unavailableRmiServiceShowsAnActionableMessage() throws Exception {
        when(gradeService.getMark("KYU001", "SPC2401"))
                .thenThrow(new RemoteException("connection refused"));

        mockMvc.perform(post("/grades/lookup")
                        .param("studentId", "KYU001")
                        .param("unitCode", "SPC2401"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Start the local RMI registry and grade server")));
    }
}
