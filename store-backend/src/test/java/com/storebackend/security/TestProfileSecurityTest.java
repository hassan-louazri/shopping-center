package com.storebackend.security;

import org.springframework.test.context.ActiveProfiles;

// Selecting "test" alone must not enable the explicitly imported test bypass.
@ActiveProfiles("test")
class TestProfileSecurityTest extends DefaultSecurityTest {
}
