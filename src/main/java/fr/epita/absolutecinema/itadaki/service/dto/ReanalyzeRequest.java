package fr.epita.absolutecinema.itadaki.service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Tell the AI it was wrong and how, to get a second analysis")
public record ReanalyzeRequest(
        @Schema(example = "Ce n'est pas du riz mais du quinoa, et la portion est plus petite")
        @NotBlank @Size(max = 500) String hint) {
}
