# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview
This is a RAG (Retrieval-Augmented Generation) Q&A system built with Spring Boot backend and Vue 3 frontend. It allows users to upload documents, build knowledge bases, and perform AI-powered question answering against their document content.

## Common Commands

### Backend (Java/Spring Boot)
- Build the project: `./mvnw clean install`
- Run the application: `./mvnw spring-boot:run`
- Run all tests: `./mvnw test`
- Run a single test: `./mvnw test -Dtest=TestClassName`
- Package the application: `./mvnw package`

### Frontend (Vue 3/Vite)
First navigate to the `frontend/` directory:
- Install dependencies: `npm install`
- Start development server: `npm run dev`
- Build for production: `npm run build`
- Preview production build: `npm run preview`

## High-Level Architecture

### Backend Structure
- **`src/main/java/site/elseif/rag_qa/`**
  - `common/`: Shared utilities, constants, exception handling, DTOs, and common configurations
  - `config/`: Spring configuration classes for security, Redis, Elasticsearch, RabbitMQ, MinIO, etc.
  - `modules/`: Core business modules:
    - `user/`: User authentication and management (JWT-based security)
    - `system/`: System-level configurations and settings
    - `document/`: Document upload, parsing (PDF, Word, Excel, etc.) and storage (MinIO)
    - `knowledge/`: Knowledge base management
    - `retrieval/`: Document embedding, vector storage (Elasticsearch) and semantic search
    - `qa/`: Question answering pipeline integrating with LLM models (Zhipu GLM, Cohere)

### Key Backend Technologies
- Spring Boot 3.5.10
- MyBatis-Plus (database access)
- MySQL (relational data storage)
- Redis (caching)
- Elasticsearch (vector storage and semantic search)
- RabbitMQ (async task processing for document parsing and embedding)
- MinIO (object storage for uploaded documents)
- JWT (authentication)
- Apache PDFBox/POI/Tika (document parsing)
- Zhipu GLM & Cohere (LLM and embedding models)

### Frontend Structure
- **`frontend/`**
  - Vue 3 + TypeScript
  - Element Plus (UI component library)
  - Pinia (state management)
  - Vue Router (routing)
  - Vite (build tool)
