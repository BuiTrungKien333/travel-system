-- WeGo / Travel System: schema PostgreSQL 17 + pgvector 0.8.2.
-- Nguon: Flyway V1-V27 va db/rag/R__00_vector_schema.sql (profile dev).
-- Xuat tu database rong da chay migration, khong xuat du lieu/owner/quyen.
-- Gom 27 bang nghiep vu, sequence, constraint, index, function va trigger.
-- Khong gom flyway_schema_history, seed, tai khoan demo hoac MongoDB.
-- Chi import vao database rong de tham khao/ERD; khong phai migration nang cap.
-- Chay ung dung: de Flyway khoi tao database, KHONG import file nay truoc.
-- Cach import va cap nhat snapshot: xem README.md, muc Co so du lieu.


-- Dumped from database version 17.10 (Debian 17.10-1.pgdg12+1)
-- Dumped by pg_dump version 17.10 (Debian 17.10-1.pgdg12+1)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Name: unaccent; Type: EXTENSION; Schema: -; Owner: -
--

CREATE EXTENSION IF NOT EXISTS unaccent WITH SCHEMA public;


--
-- Name: EXTENSION unaccent; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON EXTENSION unaccent IS 'text search dictionary that removes accents';


--
-- Name: vector; Type: EXTENSION; Schema: -; Owner: -
--

CREATE EXTENSION IF NOT EXISTS vector WITH SCHEMA public;


--
-- Name: EXTENSION vector; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON EXTENSION vector IS 'vector data type and ivfflat and hnsw access methods';


--
-- Name: capture_ai_execution(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.capture_ai_execution() RETURNS trigger
    LANGUAGE plpgsql
    AS $_$
DECLARE proposal JSONB; stages JSONB; finished TIMESTAMPTZ := clock_timestamp();
BEGIN
 IF NEW.response_json IS NULL AND NEW.failure_code IS NULL THEN RETURN NEW; END IF;
 IF OLD.response_json IS NOT NULL OR OLD.failure_code IS NOT NULL THEN RETURN NEW; END IF;
 proposal := coalesce(NEW.response_json::jsonb,'{}'::jsonb);
 SELECT coalesce(jsonb_agg(jsonb_build_object(
  'stage',left(item->>'stage',32),'source',left(item->>'source',32),
  'method',CASE WHEN item->>'method' ~ '^[A-Z0-9_]{1,100}$' THEN item->>'method' ELSE NULL END,
  'model',CASE WHEN item->>'model' ~ '^([a-zA-Z0-9._-]+/)?[a-zA-Z0-9._-]{1,100}$' THEN item->>'model' ELSE NULL END,
  'attempts',greatest(0,coalesce((item->>'attempts')::int,0)),
  'retries',greatest(0,coalesce((item->>'retries')::int,0)),
  'elapsedMillis',greatest(0,coalesce((item->>'elapsedMillis')::bigint,0)),
  'reason',CASE WHEN item->>'reason' ~ '^[A-Z0-9_]{1,100}$' THEN item->>'reason' ELSE NULL END,
  'lastProviderStatus',item->'lastProviderStatus'
 )),'[]'::jsonb) INTO stages FROM (
  SELECT value item FROM jsonb_array_elements(coalesce(proposal->'executionReport'->'stages','[]'::jsonb)) LIMIT 16
 ) filtered;
 INSERT INTO ai_execution_outbox(id,payload) VALUES (NEW.id,jsonb_build_object(
  '_id',NEW.id::text,'draftId',NEW.id::text,'schemaVersion',1,'scope','TRIP_DRAFT',
  'startedAt',(extract(epoch FROM NEW.created_at)*1000)::bigint,
  'finishedAt',(extract(epoch FROM finished)*1000)::bigint,
  'durationMs',greatest(0,(extract(epoch FROM finished-NEW.created_at)*1000)::bigint),
  'status',CASE WHEN NEW.failure_code IS NOT NULL THEN 'FAILED' ELSE coalesce(proposal->>'status','UNKNOWN') END,
  'overallMode',coalesce(proposal->'executionReport'->>'overallMode','UNAVAILABLE'),
  'failureCode',NEW.failure_code,'stages',stages,
  'routeSource',proposal->'metadata'->>'routeSource'
 )) ON CONFLICT(id) DO NOTHING;
 RETURN NEW;
END $_$;


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: admin_account_events; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.admin_account_events (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    actor_id uuid NOT NULL,
    target_id uuid NOT NULL,
    old_role character varying(20) NOT NULL,
    new_role character varying(20) NOT NULL,
    was_locked boolean NOT NULL,
    is_locked boolean NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: admin_catalog_audit_events; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.admin_catalog_audit_events (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    actor_id uuid NOT NULL,
    place_id uuid NOT NULL,
    action character varying(20) NOT NULL,
    before_data jsonb,
    after_data jsonb,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT admin_catalog_audit_events_action_check CHECK (((action)::text = ANY ((ARRAY['CREATE'::character varying, 'UPDATE'::character varying, 'REVIEW'::character varying, 'ARCHIVE'::character varying, 'RESTORE'::character varying])::text[])))
);


--
-- Name: admin_catalog_events; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.admin_catalog_events (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    actor_id uuid NOT NULL,
    place_id uuid NOT NULL,
    was_approved boolean NOT NULL,
    is_approved boolean NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: ai_execution_outbox; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ai_execution_outbox (
    id uuid NOT NULL,
    payload jsonb NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    next_attempt_at timestamp with time zone DEFAULT now() NOT NULL,
    attempts integer DEFAULT 0 NOT NULL,
    delivered_at timestamp with time zone,
    lease_token uuid,
    lease_until timestamp with time zone,
    last_error_code character varying(40)
);


--
-- Name: auth_action_tokens; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.auth_action_tokens (
    id uuid NOT NULL,
    user_id uuid NOT NULL,
    purpose character varying(20) NOT NULL,
    token_hash character varying(64) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    CONSTRAINT auth_action_tokens_purpose_check CHECK (((purpose)::text = ANY ((ARRAY['VERIFY_EMAIL'::character varying, 'PASSWORD_RESET'::character varying])::text[])))
);


--
-- Name: auth_google_challenges; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.auth_google_challenges (
    id uuid NOT NULL,
    nonce_hash character varying(64) NOT NULL,
    expires_at timestamp with time zone NOT NULL
);


--
-- Name: auth_google_link_tickets; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.auth_google_link_tickets (
    id uuid NOT NULL,
    user_id uuid NOT NULL,
    google_subject character varying(255) NOT NULL,
    email character varying(255) NOT NULL,
    token_hash character varying(64) NOT NULL,
    session_version bigint NOT NULL,
    created_at timestamp with time zone NOT NULL,
    expires_at timestamp with time zone NOT NULL
);


--
-- Name: auth_refresh_tokens; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.auth_refresh_tokens (
    id uuid NOT NULL,
    user_id uuid NOT NULL,
    token_hash character varying(64) NOT NULL,
    expires_at timestamp with time zone NOT NULL
);


--
-- Name: integration_health_checks; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.integration_health_checks (
    integration_key character varying(50) NOT NULL,
    status character varying(24) NOT NULL,
    checked_at timestamp with time zone NOT NULL,
    last_success_at timestamp with time zone,
    duration_ms bigint DEFAULT 0 NOT NULL,
    detail_code character varying(64),
    CONSTRAINT integration_health_checks_duration_ms_check CHECK ((duration_ms >= 0)),
    CONSTRAINT integration_health_checks_status_check CHECK (((status)::text = ANY ((ARRAY['UP'::character varying, 'DOWN'::character varying, 'NOT_CONFIGURED'::character varying, 'MOCK'::character varying])::text[])))
);


--
-- Name: itineraries; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.itineraries (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    trip_id uuid NOT NULL,
    name character varying(255) DEFAULT 'Default'::character varying NOT NULL,
    status character varying(20) DEFAULT 'DRAFT'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: itinerary_day_settings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.itinerary_day_settings (
    id uuid NOT NULL,
    itinerary_id uuid NOT NULL,
    day_date date NOT NULL,
    origin_name character varying(200),
    origin_address character varying(500),
    origin_latitude double precision,
    origin_longitude double precision,
    departure_time time without time zone NOT NULL,
    return_to_start boolean DEFAULT false NOT NULL,
    travel_mode character varying(20) DEFAULT 'DRIVE'::character varying NOT NULL,
    CONSTRAINT ck_day_origin_coordinates CHECK ((((origin_latitude IS NULL) AND (origin_longitude IS NULL)) OR (((origin_latitude >= ('-90'::integer)::double precision) AND (origin_latitude <= (90)::double precision)) AND ((origin_longitude >= ('-180'::integer)::double precision) AND (origin_longitude <= (180)::double precision))))),
    CONSTRAINT ck_day_origin_pair CHECK (((origin_latitude IS NULL) = (origin_longitude IS NULL))),
    CONSTRAINT ck_day_return_origin CHECK (((NOT return_to_start) OR (origin_name IS NOT NULL))),
    CONSTRAINT ck_day_travel_mode CHECK (((travel_mode)::text = ANY ((ARRAY['DRIVE'::character varying, 'WALK'::character varying, 'BICYCLE'::character varying])::text[])))
);


--
-- Name: itinerary_items; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.itinerary_items (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    itinerary_id uuid NOT NULL,
    place_id uuid NOT NULL,
    date date NOT NULL,
    start_time time without time zone,
    end_time time without time zone,
    sequence integer NOT NULL,
    distance_from_previous double precision,
    travel_time_from_previous integer,
    note text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    removed_at timestamp with time zone,
    arrival_at timestamp without time zone,
    duration_minutes integer DEFAULT 60 NOT NULL,
    CONSTRAINT chk_itinerary_item_distance_nonnegative CHECK (((distance_from_previous IS NULL) OR (distance_from_previous >= (0)::double precision))),
    CONSTRAINT chk_itinerary_item_duration_minutes CHECK (((duration_minutes >= 1) AND (duration_minutes <= 1440))),
    CONSTRAINT chk_itinerary_item_sequence_nonnegative CHECK ((sequence >= 0)),
    CONSTRAINT chk_itinerary_item_travel_minutes_nonnegative CHECK (((travel_time_from_previous IS NULL) OR (travel_time_from_previous >= 0)))
);


--
-- Name: media; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.media (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    memory_id uuid NOT NULL,
    url character varying(2048) NOT NULL,
    mime_type character varying(50),
    file_size bigint,
    width integer,
    height integer,
    display_order integer DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    upload_hash character varying(64),
    public_id character varying(1024)
);


--
-- Name: media_deletions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.media_deletions (
    media_id uuid NOT NULL,
    memory_id uuid NOT NULL,
    user_id uuid NOT NULL,
    public_id character varying(1024),
    upload_hash character varying(64),
    requested_at timestamp with time zone NOT NULL,
    next_attempt_at timestamp with time zone NOT NULL,
    attempts integer DEFAULT 0 NOT NULL,
    completed_at timestamp with time zone
);


--
-- Name: memories; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.memories (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    trip_id uuid,
    place_id uuid,
    note character varying(2000),
    experienced_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    deleted_at timestamp with time zone,
    version bigint DEFAULT 0 NOT NULL,
    client_request_id uuid,
    create_request_hash character varying(64)
);


--
-- Name: navigation_provider_usage; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.navigation_provider_usage (
    id bigint NOT NULL,
    provider character varying(40) NOT NULL,
    credits integer NOT NULL,
    charged_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT navigation_provider_usage_credits_check CHECK ((credits > 0))
);


--
-- Name: navigation_provider_usage_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.navigation_provider_usage_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: navigation_provider_usage_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.navigation_provider_usage_id_seq OWNED BY public.navigation_provider_usage.id;


--
-- Name: permissions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.permissions (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    name character varying(50) NOT NULL,
    description character varying(255),
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: place_embeddings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.place_embeddings (
    place_id uuid NOT NULL,
    model character varying(100) NOT NULL,
    content_hash character varying(64) NOT NULL,
    embedding public.vector(768) NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: place_retrieval_profiles; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.place_retrieval_profiles (
    place_id uuid NOT NULL,
    description text NOT NULL,
    tags text[] NOT NULL,
    estimated_duration_minutes integer NOT NULL,
    source_url text NOT NULL,
    reviewed_on date NOT NULL,
    verification_scope text NOT NULL,
    coordinates_quality character varying(30) DEFAULT 'APPROXIMATE_DEMO'::character varying NOT NULL,
    hours_quality character varying(30) DEFAULT 'UNKNOWN'::character varying NOT NULL,
    approved boolean DEFAULT false NOT NULL,
    content_version integer DEFAULT 1 NOT NULL,
    archived_at timestamp with time zone,
    CONSTRAINT place_retrieval_profiles_content_version_check CHECK ((content_version > 0)),
    CONSTRAINT place_retrieval_profiles_description_check CHECK ((length(description) > 0)),
    CONSTRAINT place_retrieval_profiles_estimated_duration_minutes_check CHECK ((estimated_duration_minutes > 0))
);


--
-- Name: places; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.places (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    provider_place_id character varying(255),
    name character varying(255) NOT NULL,
    address text,
    latitude double precision NOT NULL,
    longitude double precision NOT NULL,
    province_id uuid,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    opening_time time without time zone,
    closing_time time without time zone,
    place_type character varying(20) DEFAULT 'UNSPECIFIED'::character varying NOT NULL,
    weekly_opening_hours text,
    category character varying(100),
    source character varying(20) DEFAULT 'INTERNAL'::character varying NOT NULL,
    owner_id uuid,
    sample_photo_urls text[] DEFAULT '{}'::text[] NOT NULL,
    CONSTRAINT ck_place_source CHECK (((((source)::text = 'INTERNAL'::text) AND (owner_id IS NULL)) OR (((source)::text = 'USER'::text) AND (owner_id IS NOT NULL)))),
    CONSTRAINT ck_places_sample_photo_urls_count CHECK ((cardinality(sample_photo_urls) <= 8))
);


--
-- Name: provinces; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.provinces (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(10) NOT NULL,
    name character varying(100) NOT NULL
);


--
-- Name: role_permissions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.role_permissions (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    role character varying(20) NOT NULL,
    permission_id uuid NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: trip_days; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.trip_days (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    trip_id uuid NOT NULL,
    date date NOT NULL,
    start_place_id uuid,
    start_location character varying(200),
    start_time time without time zone,
    return_to_start boolean DEFAULT false NOT NULL,
    transport character varying(20) DEFAULT 'CAR'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: trip_places; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.trip_places (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    trip_id uuid NOT NULL,
    place_id uuid NOT NULL,
    priority integer DEFAULT 0,
    estimated_duration integer,
    notes text,
    planned_order integer,
    visited boolean DEFAULT false NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: trip_planning_drafts; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.trip_planning_drafts (
    id uuid NOT NULL,
    trip_id uuid NOT NULL,
    user_id uuid NOT NULL,
    client_request_id uuid NOT NULL,
    request_json text NOT NULL,
    trip_version bigint NOT NULL,
    source_revision text NOT NULL,
    response_json text,
    created_at timestamp with time zone NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    applied_at timestamp with time zone,
    failure_code character varying(64)
);


--
-- Name: trips; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.trips (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    name character varying(255) NOT NULL,
    destination character varying(255),
    start_date date,
    end_date date,
    preferences text,
    constraints text,
    status character varying(20) DEFAULT 'PLANNING'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    deleted_at timestamp with time zone,
    time_zone character varying(64) DEFAULT 'Asia/Ho_Chi_Minh'::character varying NOT NULL,
    version bigint DEFAULT 0 NOT NULL,
    destination_province_id uuid,
    budget_amount bigint,
    budget_currency character varying(3),
    accommodation character varying(200),
    notes character varying(1000),
    client_request_id uuid,
    create_request_hash character varying(64),
    transportation character varying(50),
    budget numeric(19,2),
    description text,
    cover_image character varying(2048),
    CONSTRAINT ck_trip_budget CHECK ((((budget_amount IS NULL) AND (budget_currency IS NULL)) OR ((budget_amount IS NOT NULL) AND ((budget_amount >= 0) AND (budget_amount <= '1000000000000'::bigint)) AND (budget_currency IS NOT NULL) AND ((budget_currency)::text = 'VND'::text)))),
    CONSTRAINT ck_trip_timezone CHECK (((time_zone)::text = 'Asia/Ho_Chi_Minh'::text)),
    CONSTRAINT trips_budget_check CHECK ((budget >= (0)::numeric))
);


--
-- Name: users; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.users (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    full_name character varying(100) NOT NULL,
    email character varying(255) NOT NULL,
    password_hash character varying(255),
    role character varying(20) DEFAULT 'USER'::character varying NOT NULL,
    avatar_url character varying(1000),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    deleted_at timestamp with time zone,
    email_verified_at timestamp with time zone,
    session_version bigint DEFAULT 0 NOT NULL,
    google_subject character varying(255),
    locked_at timestamp with time zone
);


--
-- Name: navigation_provider_usage id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.navigation_provider_usage ALTER COLUMN id SET DEFAULT nextval('public.navigation_provider_usage_id_seq'::regclass);


--
-- Name: admin_account_events admin_account_events_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.admin_account_events
    ADD CONSTRAINT admin_account_events_pkey PRIMARY KEY (id);


--
-- Name: admin_catalog_audit_events admin_catalog_audit_events_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.admin_catalog_audit_events
    ADD CONSTRAINT admin_catalog_audit_events_pkey PRIMARY KEY (id);


--
-- Name: admin_catalog_events admin_catalog_events_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.admin_catalog_events
    ADD CONSTRAINT admin_catalog_events_pkey PRIMARY KEY (id);


--
-- Name: ai_execution_outbox ai_execution_outbox_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ai_execution_outbox
    ADD CONSTRAINT ai_execution_outbox_pkey PRIMARY KEY (id);


--
-- Name: auth_action_tokens auth_action_tokens_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_action_tokens
    ADD CONSTRAINT auth_action_tokens_pkey PRIMARY KEY (id);


--
-- Name: auth_action_tokens auth_action_tokens_token_hash_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_action_tokens
    ADD CONSTRAINT auth_action_tokens_token_hash_key UNIQUE (token_hash);


--
-- Name: auth_google_challenges auth_google_challenges_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_google_challenges
    ADD CONSTRAINT auth_google_challenges_pkey PRIMARY KEY (id);


--
-- Name: auth_google_link_tickets auth_google_link_tickets_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_google_link_tickets
    ADD CONSTRAINT auth_google_link_tickets_pkey PRIMARY KEY (id);


--
-- Name: auth_google_link_tickets auth_google_link_tickets_token_hash_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_google_link_tickets
    ADD CONSTRAINT auth_google_link_tickets_token_hash_key UNIQUE (token_hash);


--
-- Name: auth_refresh_tokens auth_refresh_tokens_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_refresh_tokens
    ADD CONSTRAINT auth_refresh_tokens_pkey PRIMARY KEY (id);


--
-- Name: trips ck_trip_date_range; Type: CHECK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE public.trips
    ADD CONSTRAINT ck_trip_date_range CHECK ((((start_date IS NULL) AND (end_date IS NULL)) OR ((start_date IS NOT NULL) AND (end_date IS NOT NULL) AND (end_date >= start_date) AND ((end_date - start_date) < 365)))) NOT VALID;


--
-- Name: integration_health_checks integration_health_checks_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.integration_health_checks
    ADD CONSTRAINT integration_health_checks_pkey PRIMARY KEY (integration_key);


--
-- Name: itineraries itineraries_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.itineraries
    ADD CONSTRAINT itineraries_pkey PRIMARY KEY (id);


--
-- Name: itinerary_day_settings itinerary_day_settings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.itinerary_day_settings
    ADD CONSTRAINT itinerary_day_settings_pkey PRIMARY KEY (id);


--
-- Name: itinerary_items itinerary_items_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.itinerary_items
    ADD CONSTRAINT itinerary_items_pkey PRIMARY KEY (id);


--
-- Name: media_deletions media_deletions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.media_deletions
    ADD CONSTRAINT media_deletions_pkey PRIMARY KEY (media_id);


--
-- Name: media media_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.media
    ADD CONSTRAINT media_pkey PRIMARY KEY (id);


--
-- Name: memories memories_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.memories
    ADD CONSTRAINT memories_pkey PRIMARY KEY (id);


--
-- Name: navigation_provider_usage navigation_provider_usage_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.navigation_provider_usage
    ADD CONSTRAINT navigation_provider_usage_pkey PRIMARY KEY (id);


--
-- Name: permissions permissions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.permissions
    ADD CONSTRAINT permissions_pkey PRIMARY KEY (id);


--
-- Name: place_embeddings place_embeddings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.place_embeddings
    ADD CONSTRAINT place_embeddings_pkey PRIMARY KEY (place_id, model);


--
-- Name: place_retrieval_profiles place_retrieval_profiles_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.place_retrieval_profiles
    ADD CONSTRAINT place_retrieval_profiles_pkey PRIMARY KEY (place_id);


--
-- Name: places places_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.places
    ADD CONSTRAINT places_pkey PRIMARY KEY (id);


--
-- Name: provinces provinces_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.provinces
    ADD CONSTRAINT provinces_pkey PRIMARY KEY (id);


--
-- Name: role_permissions role_permissions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.role_permissions
    ADD CONSTRAINT role_permissions_pkey PRIMARY KEY (id);


--
-- Name: trip_days trip_days_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trip_days
    ADD CONSTRAINT trip_days_pkey PRIMARY KEY (id);


--
-- Name: trip_places trip_places_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trip_places
    ADD CONSTRAINT trip_places_pkey PRIMARY KEY (id);


--
-- Name: trip_planning_drafts trip_planning_drafts_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trip_planning_drafts
    ADD CONSTRAINT trip_planning_drafts_pkey PRIMARY KEY (id);


--
-- Name: trip_planning_drafts trip_planning_drafts_trip_id_client_request_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trip_planning_drafts
    ADD CONSTRAINT trip_planning_drafts_trip_id_client_request_id_key UNIQUE (trip_id, client_request_id);


--
-- Name: trips trips_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trips
    ADD CONSTRAINT trips_pkey PRIMARY KEY (id);


--
-- Name: auth_action_tokens uk_auth_action_tokens_user_purpose; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_action_tokens
    ADD CONSTRAINT uk_auth_action_tokens_user_purpose UNIQUE (user_id, purpose);


--
-- Name: auth_google_link_tickets uk_auth_google_link_user_subject; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_google_link_tickets
    ADD CONSTRAINT uk_auth_google_link_user_subject UNIQUE (user_id, google_subject);


--
-- Name: auth_refresh_tokens uk_auth_refresh_tokens_hash; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_refresh_tokens
    ADD CONSTRAINT uk_auth_refresh_tokens_hash UNIQUE (token_hash);


--
-- Name: permissions uk_permissions_name; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.permissions
    ADD CONSTRAINT uk_permissions_name UNIQUE (name);


--
-- Name: provinces uk_provinces_code; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.provinces
    ADD CONSTRAINT uk_provinces_code UNIQUE (code);


--
-- Name: role_permissions uk_role_permissions; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.role_permissions
    ADD CONSTRAINT uk_role_permissions UNIQUE (role, permission_id);


--
-- Name: trips uk_trip_create_request; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trips
    ADD CONSTRAINT uk_trip_create_request UNIQUE (user_id, client_request_id);


--
-- Name: trip_days uk_trip_day; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trip_days
    ADD CONSTRAINT uk_trip_day UNIQUE (trip_id, date);


--
-- Name: trip_places uk_trip_places; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trip_places
    ADD CONSTRAINT uk_trip_places UNIQUE (trip_id, place_id);


--
-- Name: users uk_users_email; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT uk_users_email UNIQUE (email);


--
-- Name: users uk_users_google_subject; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT uk_users_google_subject UNIQUE (google_subject);


--
-- Name: itinerary_day_settings uq_itinerary_day_settings; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.itinerary_day_settings
    ADD CONSTRAINT uq_itinerary_day_settings UNIQUE (itinerary_id, day_date);


--
-- Name: users users_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_pkey PRIMARY KEY (id);


--
-- Name: idx_admin_account_events_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_admin_account_events_created ON public.admin_account_events USING btree (created_at DESC);


--
-- Name: idx_admin_catalog_audit_place_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_admin_catalog_audit_place_created ON public.admin_catalog_audit_events USING btree (place_id, created_at DESC);


--
-- Name: idx_auth_action_tokens_expiry; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_auth_action_tokens_expiry ON public.auth_action_tokens USING btree (expires_at);


--
-- Name: idx_auth_google_challenges_expiry; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_auth_google_challenges_expiry ON public.auth_google_challenges USING btree (expires_at);


--
-- Name: idx_auth_google_links_expiry; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_auth_google_links_expiry ON public.auth_google_link_tickets USING btree (expires_at);


--
-- Name: idx_auth_google_links_subject; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_auth_google_links_subject ON public.auth_google_link_tickets USING btree (google_subject);


--
-- Name: idx_auth_refresh_tokens_expires_at; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_auth_refresh_tokens_expires_at ON public.auth_refresh_tokens USING btree (expires_at);


--
-- Name: idx_auth_refresh_tokens_user_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_auth_refresh_tokens_user_id ON public.auth_refresh_tokens USING btree (user_id);


--
-- Name: idx_itineraries_trip_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_itineraries_trip_id ON public.itineraries USING btree (trip_id);


--
-- Name: idx_itinerary_items_active; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_itinerary_items_active ON public.itinerary_items USING btree (itinerary_id, date) WHERE (removed_at IS NULL);


--
-- Name: idx_itinerary_items_date; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_itinerary_items_date ON public.itinerary_items USING btree (date);


--
-- Name: idx_itinerary_items_itinerary_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_itinerary_items_itinerary_id ON public.itinerary_items USING btree (itinerary_id);


--
-- Name: idx_itinerary_items_schedule_order; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_itinerary_items_schedule_order ON public.itinerary_items USING btree (itinerary_id, date, sequence, id);


--
-- Name: idx_media_deletion_pending; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_media_deletion_pending ON public.media_deletions USING btree (next_attempt_at, media_id) WHERE (completed_at IS NULL);


--
-- Name: idx_media_memory_display_order; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_media_memory_display_order ON public.media USING btree (memory_id, display_order);


--
-- Name: idx_media_memory_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_media_memory_id ON public.media USING btree (memory_id);


--
-- Name: idx_memories_deleted_at; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_memories_deleted_at ON public.memories USING btree (deleted_at);


--
-- Name: idx_memories_deleted_cleanup; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_memories_deleted_cleanup ON public.memories USING btree (id) WHERE (deleted_at IS NOT NULL);


--
-- Name: idx_memories_owner_experienced; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_memories_owner_experienced ON public.memories USING btree (user_id, experienced_at DESC, id DESC) WHERE (deleted_at IS NULL);


--
-- Name: idx_memories_place_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_memories_place_id ON public.memories USING btree (place_id);


--
-- Name: idx_memories_trip_deleted; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_memories_trip_deleted ON public.memories USING btree (trip_id, deleted_at);


--
-- Name: idx_memories_trip_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_memories_trip_id ON public.memories USING btree (trip_id);


--
-- Name: idx_memories_trip_user_deleted; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_memories_trip_user_deleted ON public.memories USING btree (trip_id, user_id, deleted_at);


--
-- Name: idx_memories_user_deleted; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_memories_user_deleted ON public.memories USING btree (user_id, deleted_at);


--
-- Name: idx_memories_user_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_memories_user_id ON public.memories USING btree (user_id);


--
-- Name: idx_navigation_provider_usage_charged; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_navigation_provider_usage_charged ON public.navigation_provider_usage USING btree (provider, charged_at);


--
-- Name: idx_owned_trip_page; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_owned_trip_page ON public.trips USING btree (user_id, created_at DESC, id DESC) WHERE (deleted_at IS NULL);


--
-- Name: idx_permissions_name; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_permissions_name ON public.permissions USING btree (name);


--
-- Name: idx_place_retrieval_profiles_active; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_place_retrieval_profiles_active ON public.place_retrieval_profiles USING btree (approved, place_id) WHERE (archived_at IS NULL);


--
-- Name: idx_places_internal_province_name; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_places_internal_province_name ON public.places USING btree (province_id, name, id) WHERE ((source)::text = 'INTERNAL'::text);


--
-- Name: idx_places_provider_place_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_places_provider_place_id ON public.places USING btree (provider_place_id);


--
-- Name: idx_places_province_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_places_province_id ON public.places USING btree (province_id);


--
-- Name: idx_role_permissions_role; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_role_permissions_role ON public.role_permissions USING btree (role);


--
-- Name: idx_trip_places_place_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_trip_places_place_id ON public.trip_places USING btree (place_id);


--
-- Name: idx_trip_places_trip_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_trip_places_trip_id ON public.trip_places USING btree (trip_id);


--
-- Name: idx_trips_deleted_at; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_trips_deleted_at ON public.trips USING btree (deleted_at);


--
-- Name: idx_trips_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_trips_status ON public.trips USING btree (status);


--
-- Name: idx_trips_user_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_trips_user_id ON public.trips USING btree (user_id);


--
-- Name: idx_users_deleted_at; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_users_deleted_at ON public.users USING btree (deleted_at);


--
-- Name: idx_users_role; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_users_role ON public.users USING btree (role);


--
-- Name: ix_ai_execution_outbox_pending; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_ai_execution_outbox_pending ON public.ai_execution_outbox USING btree (next_attempt_at) WHERE (delivered_at IS NULL);


--
-- Name: ix_trip_planning_drafts_owner_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_trip_planning_drafts_owner_created ON public.trip_planning_drafts USING btree (user_id, created_at);


--
-- Name: uq_media_deletion_upload; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_media_deletion_upload ON public.media_deletions USING btree (memory_id, upload_hash) WHERE (upload_hash IS NOT NULL);


--
-- Name: uq_media_memory_upload; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_media_memory_upload ON public.media USING btree (memory_id, upload_hash);


--
-- Name: uq_memory_create_request; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_memory_create_request ON public.memories USING btree (user_id, client_request_id);


--
-- Name: trip_planning_drafts trip_draft_execution_outbox; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trip_draft_execution_outbox AFTER UPDATE OF response_json, failure_code ON public.trip_planning_drafts FOR EACH ROW EXECUTE FUNCTION public.capture_ai_execution();


--
-- Name: admin_account_events admin_account_events_actor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.admin_account_events
    ADD CONSTRAINT admin_account_events_actor_id_fkey FOREIGN KEY (actor_id) REFERENCES public.users(id);


--
-- Name: admin_account_events admin_account_events_target_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.admin_account_events
    ADD CONSTRAINT admin_account_events_target_id_fkey FOREIGN KEY (target_id) REFERENCES public.users(id);


--
-- Name: admin_catalog_audit_events admin_catalog_audit_events_actor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.admin_catalog_audit_events
    ADD CONSTRAINT admin_catalog_audit_events_actor_id_fkey FOREIGN KEY (actor_id) REFERENCES public.users(id);


--
-- Name: admin_catalog_audit_events admin_catalog_audit_events_place_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.admin_catalog_audit_events
    ADD CONSTRAINT admin_catalog_audit_events_place_id_fkey FOREIGN KEY (place_id) REFERENCES public.places(id);


--
-- Name: admin_catalog_events admin_catalog_events_actor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.admin_catalog_events
    ADD CONSTRAINT admin_catalog_events_actor_id_fkey FOREIGN KEY (actor_id) REFERENCES public.users(id);


--
-- Name: admin_catalog_events admin_catalog_events_place_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.admin_catalog_events
    ADD CONSTRAINT admin_catalog_events_place_id_fkey FOREIGN KEY (place_id) REFERENCES public.places(id);


--
-- Name: auth_action_tokens auth_action_tokens_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_action_tokens
    ADD CONSTRAINT auth_action_tokens_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: auth_google_link_tickets auth_google_link_tickets_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_google_link_tickets
    ADD CONSTRAINT auth_google_link_tickets_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: auth_refresh_tokens auth_refresh_tokens_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_refresh_tokens
    ADD CONSTRAINT auth_refresh_tokens_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: itineraries fk_itineraries_trip; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.itineraries
    ADD CONSTRAINT fk_itineraries_trip FOREIGN KEY (trip_id) REFERENCES public.trips(id);


--
-- Name: itinerary_items fk_itinerary_items_itinerary; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.itinerary_items
    ADD CONSTRAINT fk_itinerary_items_itinerary FOREIGN KEY (itinerary_id) REFERENCES public.itineraries(id);


--
-- Name: itinerary_items fk_itinerary_items_place; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.itinerary_items
    ADD CONSTRAINT fk_itinerary_items_place FOREIGN KEY (place_id) REFERENCES public.places(id);


--
-- Name: media fk_media_memory; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.media
    ADD CONSTRAINT fk_media_memory FOREIGN KEY (memory_id) REFERENCES public.memories(id);


--
-- Name: memories fk_memories_place; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.memories
    ADD CONSTRAINT fk_memories_place FOREIGN KEY (place_id) REFERENCES public.places(id);


--
-- Name: memories fk_memories_trip; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.memories
    ADD CONSTRAINT fk_memories_trip FOREIGN KEY (trip_id) REFERENCES public.trips(id);


--
-- Name: memories fk_memories_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.memories
    ADD CONSTRAINT fk_memories_user FOREIGN KEY (user_id) REFERENCES public.users(id);


--
-- Name: places fk_places_province; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.places
    ADD CONSTRAINT fk_places_province FOREIGN KEY (province_id) REFERENCES public.provinces(id);


--
-- Name: role_permissions fk_role_permissions_permission; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.role_permissions
    ADD CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES public.permissions(id) ON DELETE CASCADE;


--
-- Name: trip_places fk_trip_places_place; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trip_places
    ADD CONSTRAINT fk_trip_places_place FOREIGN KEY (place_id) REFERENCES public.places(id);


--
-- Name: trip_places fk_trip_places_trip; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trip_places
    ADD CONSTRAINT fk_trip_places_trip FOREIGN KEY (trip_id) REFERENCES public.trips(id);


--
-- Name: trips fk_trips_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trips
    ADD CONSTRAINT fk_trips_user FOREIGN KEY (user_id) REFERENCES public.users(id);


--
-- Name: itinerary_day_settings itinerary_day_settings_itinerary_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.itinerary_day_settings
    ADD CONSTRAINT itinerary_day_settings_itinerary_id_fkey FOREIGN KEY (itinerary_id) REFERENCES public.itineraries(id) ON DELETE CASCADE;


--
-- Name: media_deletions media_deletions_memory_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.media_deletions
    ADD CONSTRAINT media_deletions_memory_id_fkey FOREIGN KEY (memory_id) REFERENCES public.memories(id);


--
-- Name: media_deletions media_deletions_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.media_deletions
    ADD CONSTRAINT media_deletions_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id);


--
-- Name: place_embeddings place_embeddings_place_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.place_embeddings
    ADD CONSTRAINT place_embeddings_place_id_fkey FOREIGN KEY (place_id) REFERENCES public.place_retrieval_profiles(place_id) ON DELETE CASCADE;


--
-- Name: place_retrieval_profiles place_retrieval_profiles_place_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.place_retrieval_profiles
    ADD CONSTRAINT place_retrieval_profiles_place_id_fkey FOREIGN KEY (place_id) REFERENCES public.places(id) ON DELETE CASCADE;


--
-- Name: places places_owner_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.places
    ADD CONSTRAINT places_owner_id_fkey FOREIGN KEY (owner_id) REFERENCES public.users(id);


--
-- Name: trip_days trip_days_start_place_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trip_days
    ADD CONSTRAINT trip_days_start_place_id_fkey FOREIGN KEY (start_place_id) REFERENCES public.places(id);


--
-- Name: trip_days trip_days_trip_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trip_days
    ADD CONSTRAINT trip_days_trip_id_fkey FOREIGN KEY (trip_id) REFERENCES public.trips(id);


--
-- Name: trip_planning_drafts trip_planning_drafts_trip_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trip_planning_drafts
    ADD CONSTRAINT trip_planning_drafts_trip_id_fkey FOREIGN KEY (trip_id) REFERENCES public.trips(id) ON DELETE CASCADE;


--
-- Name: trip_planning_drafts trip_planning_drafts_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trip_planning_drafts
    ADD CONSTRAINT trip_planning_drafts_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: trips trips_destination_province_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trips
    ADD CONSTRAINT trips_destination_province_id_fkey FOREIGN KEY (destination_province_id) REFERENCES public.provinces(id);


--
-- PostgreSQL database dump complete
--
