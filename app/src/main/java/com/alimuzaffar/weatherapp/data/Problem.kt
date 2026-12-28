package com.alimuzaffar.weatherapp.data

import androidx.annotation.StringRes
import com.alimuzaffar.weatherapp.R

/** What the user can do about a [Problem]. */
enum class Remedy(@param:StringRes val label: Int) {
    RETRY(R.string.action_retry),
    SEARCH(R.string.action_search_place),
    APP_SETTINGS(R.string.action_app_settings),
    LOCATION_SETTINGS(R.string.action_location_settings),
}

/** Everything that can go wrong, with its message in plain words and the way out of it. */
enum class Problem(@param:StringRes val message: Int, val remedy: Remedy?) {
    NO_KEY(R.string.problem_no_key, null),
    INVALID_KEY(R.string.problem_invalid_key, Remedy.RETRY),
    OFFLINE(R.string.problem_offline, Remedy.RETRY),
    TIMEOUT(R.string.problem_timeout, Remedy.RETRY),
    TOO_MANY_REQUESTS(R.string.problem_too_many_requests, Remedy.RETRY),
    SERVER(R.string.problem_server, Remedy.RETRY),
    BAD_ANSWER(R.string.problem_bad_answer, Remedy.RETRY),
    UNKNOWN_PLACE(R.string.problem_unknown_place, Remedy.SEARCH),

    // The search field is right above these, so they need no button.
    NO_RESULTS(R.string.problem_no_results, null),
    INVALID_COORDINATES(R.string.problem_invalid_coordinates, null),
    LOCATION_DENIED(R.string.problem_location_denied, null),

    LOCATION_BLOCKED(R.string.problem_location_blocked, Remedy.APP_SETTINGS),
    LOCATION_OFF(R.string.problem_location_off, Remedy.LOCATION_SETTINGS),
    LOCATION_NOT_FOUND(R.string.problem_location_not_found, Remedy.RETRY),
}

class WeatherException(val problem: Problem, cause: Throwable? = null) :
    Exception(problem.name, cause)
