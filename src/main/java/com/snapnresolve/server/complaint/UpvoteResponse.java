package com.snapnresolve.server.complaint;

import com.fasterxml.jackson.annotation.JsonProperty;

/** POST /api/complaints/{id}/upvote: is it upvoted now, and the new total. */
public record UpvoteResponse(
        boolean upvoted,
        @JsonProperty("upvote_count") int upvoteCount) {
}
