package school.faang.user_service.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import school.faang.user_service.dto.CountryDto;
import school.faang.user_service.repository.CountryRepository;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/countries")
public class CountryController {

    private final CountryRepository countryRepository;

    @GetMapping
    public List<CountryDto> getCountries() {
        return countryRepository.findAll(Sort.by("title")).stream()
                .map(country -> new CountryDto(country.getId(), country.getTitle()))
                .toList();
    }
}
