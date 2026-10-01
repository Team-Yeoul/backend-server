CREATE TABLE attendance_records (
    user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    attendance_date DATE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, attendance_date)
);

CREATE TABLE diary_drafts (
    user_id UUID PRIMARY KEY REFERENCES users(user_id) ON DELETE CASCADE,
    content TEXT NOT NULL,
    revision BIGINT NOT NULL CHECK (revision > 0),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE peer_feedback_invitations (
    invitation_id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    submitted_at TIMESTAMP WITH TIME ZONE,
    revoked_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX idx_peer_invitations_owner ON peer_feedback_invitations(user_id, created_at);
CREATE TABLE peer_feedback_answers (
    feedback_id UUID PRIMARY KEY,
    invitation_id UUID NOT NULL UNIQUE REFERENCES peer_feedback_invitations(invitation_id) ON DELETE CASCADE,
    strengths VARCHAR(2000) NOT NULL,
    growth_areas VARCHAR(2000) NOT NULL,
    impression VARCHAR(2000) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
