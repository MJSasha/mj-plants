package dev.mjplants

import org.junit.Assert.*
import org.junit.Test

class RecognitionTest {
    private fun prediction(vararg scores: Double) = Prediction(scores.map { PlantLabel("Name", "Species", it) })

    @Test fun lowOrSimilarScoresAreUncertain() {
        assertTrue(prediction(.39).uncertain)
        assertTrue(prediction(.48, .46).uncertain)
        assertFalse(prediction(.96).uncertain)
    }

    @Test fun credentialsAndRateLimitHaveDifferentRecovery() {
        assertEquals(ScanIssue.Key, issueForStatus(401))
        assertEquals(ScanIssue.Key, issueForStatus(403))
        assertEquals(ScanIssue.Limit, issueForStatus(429))
    }

    @Test fun invalidImageAndNoMatchesAreNotNetworkErrors() {
        assertEquals(ScanIssue.Image, issueForStatus(413))
        assertEquals(ScanIssue.NoMatch, issueForStatus(404))
        assertNull(issueForStatus(200))
    }

    @Test fun redirectsAndUnexpectedResponsesAreRejected() {
        for (code in listOf(204, 301, 302, 307, 308, 500, 503)) {
            assertEquals(ScanIssue.Service, issueForStatus(code))
        }
    }
}
