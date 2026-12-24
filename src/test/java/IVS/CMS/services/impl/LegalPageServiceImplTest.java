package IVS.CMS.services.impl;

import IVS.CMS.domain.LegalPage;
import IVS.CMS.repositories.LegalPageRepository;
import IVS.CMS.services.dto.request.ReqUpdateLegalPageDTO;
import IVS.CMS.services.error.BadRequestException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LegalPageServiceImplTest {
    @Mock
    private LegalPageRepository repository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private LegalPageServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new LegalPageServiceImpl(repository, objectMapper);
    }

    @Test
    void getPageReturnsStoredPageOrEmptyPageWithSelectedKey() {
        when(repository.findPage("privacy")).thenReturn(Optional.empty());

        LegalPage page = service.getPage("privacy");

        assertEquals("privacy", page.getPageKey());
        assertEquals(null, page.getContentJson());
    }

    @Test
    void savePageInsertsInitialDocumentAndNormalizesItsKind() {
        ReqUpdateLegalPageDTO request = request("{\"hero\":{\"title\":\"Privacy\"}}");
        when(repository.findPage("privacy")).thenReturn(Optional.empty());
        when(repository.insert(any(LegalPage.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LegalPage saved = service.savePage("privacy", request, 7L);

        assertEquals("privacy", saved.getPageKey());
        assertEquals(7L, saved.getCreatedBy());
        try {
            assertEquals("privacy", objectMapper.readTree(saved.getContentJson()).get("kind").asText());
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }
        verify(repository).insert(any(LegalPage.class));
    }

    @Test
    void savePageRejectsInvalidPageKeyBeforeRepositoryAccess() {
        assertThrows(
                BadRequestException.class,
                () -> service.savePage("about", request("{\"kind\":\"about\"}"), 7L));
        verifyNoInteractions(repository);
    }

    @Test
    void savePageRejectsNonObjectJson() {
        assertThrows(
                BadRequestException.class,
                () -> service.savePage("terms", request("[]"), 7L));
        verifyNoInteractions(repository);
    }

    private ReqUpdateLegalPageDTO request(String contentJson) {
        ReqUpdateLegalPageDTO request = new ReqUpdateLegalPageDTO();
        request.setContentJson(contentJson);
        return request;
    }
}
