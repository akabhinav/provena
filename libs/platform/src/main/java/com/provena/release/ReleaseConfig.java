package com.provena.release;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/** Add this to a service that keeps its own copy of published agents. */
@Configuration
@ComponentScan("com.provena.release")
public class ReleaseConfig {}
