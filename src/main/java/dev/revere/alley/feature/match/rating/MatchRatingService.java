package dev.revere.alley.feature.match.rating;

import dev.revere.alley.bootstrap.lifecycle.Service;
import dev.revere.alley.feature.match.Match;

public interface MatchRatingService extends Service {
    MatchRatingResult calculate(Match match);
}
