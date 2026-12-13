package dev.sivalabs.helpdesk.tickets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.sivalabs.helpdesk.BaseIT;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The MCP tools (R11), called through a real MCP client over HTTP and signed in as different users.
 *
 * <p>Every test starts with the seeded categories, the administrator, two residents, Priya and Arjun, and a staff
 * member, Ravi, who handles Plumbing, all with the password {@code secret123}, and no tickets.
 */
@Sql("/test-data.sql")
class TicketMcpToolsTests extends BaseIT {

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    PasswordEncoder passwordEncoder;

    final List<McpSyncClient> clients = new ArrayList<>();

    @BeforeEach
    void setUp() {
        var password = passwordEncoder.encode("secret123");
        tx.executeWithoutResult(s -> {
            jdbcTemplate.update("update users set password = ? where id = 1", password);
            jdbcTemplate.update(
                    "insert into users(id, email, password, name, role) values"
                            + " (900, 'priya@example.com', ?, 'Priya Nair', 'ROLE_USER'),"
                            + " (902, 'arjun@example.com', ?, 'Arjun Reddy', 'ROLE_USER'),"
                            + " (901, 'ravi@example.com', ?, 'Ravi Kumar', 'ROLE_STAFF')",
                    password,
                    password,
                    password);
            jdbcTemplate.update("insert into staff_categories(user_id, category_id) values (901, 1)");
        });
    }

    @AfterEach
    void closeClients() {
        clients.forEach(McpSyncClient::closeGracefully);
    }

    McpSyncClient client(String email) {
        var token = Base64.getEncoder().encodeToString((email + ":secret123").getBytes(StandardCharsets.UTF_8));
        var transport = HttpClientStreamableHttpTransport.builder("http://localhost:" + port)
                .endpoint("/mcp")
                .httpRequestCustomizer(
                        (builder, method, uri, body, context) -> builder.header("Authorization", "Basic " + token))
                .build();
        var client =
                McpClient.sync(transport).requestTimeout(Duration.ofSeconds(20)).build();
        clients.add(client);
        client.initialize();
        return client;
    }

    static McpSchema.CallToolResult call(McpSyncClient client, String tool, Map<String, Object> args) {
        return client.callTool(new McpSchema.CallToolRequest(tool, args));
    }

    static String text(McpSchema.CallToolResult result) {
        return ((McpSchema.TextContent) result.content().getFirst()).text();
    }

    Long createAsResident() {
        var result = call(
                client("priya@example.com"),
                "create_ticket",
                Map.of(
                        "title", "Kitchen sink leaking",
                        "description", "Water drips under the sink in A-101.",
                        "priority", "HIGH",
                        "categoryId", 1));
        assertThat(result.isError()).as(text(result)).isNotEqualTo(Boolean.TRUE);
        return jdbcTemplate.queryForObject("select id from tickets", Long.class);
    }

    @Test
    @DisplayName("R11.1 — offers tools to list categories and tickets, get, create, comment, move and assign a ticket")
    void givenAResidentSignedIn_whenTheirClientListsTheTools_thenTheTicketToolsAreOffered() {
        // given
        var priya = client("priya@example.com");

        // when
        var tools = priya.listTools().tools().stream().map(McpSchema.Tool::name).toList();

        // then
        assertThat(tools)
                .contains(
                        "list_categories",
                        "list_tickets",
                        "get_ticket",
                        "create_ticket",
                        "add_comment",
                        "change_ticket_status",
                        "assign_ticket");
    }

    @Test
    @DisplayName("R11.2 — refuses a client that does not sign in")
    void givenAClientWithoutCredentials_whenItConnects_thenItIsRefused() {
        // given
        var transport = HttpClientStreamableHttpTransport.builder("http://localhost:" + port)
                .endpoint("/mcp")
                .build();
        var anonymous =
                McpClient.sync(transport).requestTimeout(Duration.ofSeconds(10)).build();
        clients.add(anonymous);

        // when
        var connecting = (Runnable) anonymous::initialize;

        // then
        assertThatThrownBy(connecting::run).isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("R11.3 — creates a ticket as the signed-in resident and assigns it as R1.2 says")
    void givenRaviHandlesPlumbing_whenPriyasClientCreatesAPlumbingTicket_thenItIsHersAndAssignedToRavi() {
        // given Ravi handles Plumbing

        // when
        var id = createAsResident();

        // then
        assertThat(jdbcTemplate.queryForMap("select * from tickets where id = ?", id))
                .containsEntry("created_by", 900L)
                .containsEntry("assigned_to", 901L)
                .containsEntry("priority", "HIGH");
        assertThat(text(call(client("priya@example.com"), "list_tickets", Map.of())))
                .contains("Kitchen sink leaking");
    }

    @Test
    @DisplayName("R11.3 — reports another resident's ticket as not found and leaves it out of their list")
    void givenPriyasTicket_whenArjunsClientAsksForItAndListsTickets_thenItIsNotFoundNorListed() {
        // given
        var id = createAsResident();
        var arjun = client("arjun@example.com");

        // when
        var asked = call(arjun, "get_ticket", Map.of("ticketId", id));
        var listed = text(call(arjun, "list_tickets", Map.of()));

        // then
        assertThat(asked.isError()).isTrue();
        assertThat(text(asked)).contains("not found");
        assertThat(listed).doesNotContain("Kitchen sink leaking");
    }

    @Test
    @DisplayName("R11.3 — refuses a ticket created through a staff member's client")
    void givenRaviSignedIn_whenHisClientCreatesATicket_thenItIsRefusedAndNothingIsStored() {
        // given
        var ravi = client("ravi@example.com");

        // when
        var created = call(
                ravi, "create_ticket", Map.of("title", "x", "description", "x", "priority", "LOW", "categoryId", 1));

        // then
        assertThat(created.isError()).isTrue();
        assertThat(jdbcTemplate.queryForObject("select count(*) from tickets", Long.class))
                .isZero();
    }

    @Test
    @DisplayName("R11.3 — lets the assigned staff member move the ticket and comment, the raiser seeing both")
    void givenPriyasTicketAssignedToRavi_whenHisClientStartsWorkAndComments_thenPriyaSeesTheStatusAndComment() {
        // given
        var id = createAsResident();
        var ravi = client("ravi@example.com");

        // when
        var moved = call(ravi, "change_ticket_status", Map.of("ticketId", id, "status", "IN_PROGRESS"));
        call(ravi, "add_comment", Map.of("ticketId", id, "content", "On my way."));

        // then
        assertThat(moved.isError()).as(text(moved)).isNotEqualTo(Boolean.TRUE);
        assertThat(text(call(client("priya@example.com"), "get_ticket", Map.of("ticketId", id))))
                .contains("On my way.")
                .contains("IN_PROGRESS");
    }

    @Test
    @DisplayName("R11.3 — refuses a move through the raiser's client")
    void givenPriyasTicket_whenHerClientMarksItResolved_thenTheMoveIsRefused() {
        // given
        var id = createAsResident();

        // when
        var moved =
                call(client("priya@example.com"), "change_ticket_status", Map.of("ticketId", id, "status", "RESOLVED"));

        // then
        assertThat(moved.isError()).isTrue();
        assertThat(jdbcTemplate.queryForObject("select status from tickets where id = ?", String.class, id))
                .isEqualTo("OPEN");
    }

    @Test
    @DisplayName("R11.3 — lets only the admin's client assign a ticket")
    void givenPriyasTicket_whenHerClientAndTheAdminsAssignIt_thenOnlyTheAdminsAssignmentIsAccepted() {
        // given
        var id = createAsResident();

        // when
        var byPriya = call(client("priya@example.com"), "assign_ticket", Map.of("ticketId", id, "staffId", 901));
        var byAdmin = call(client("admin@gmail.com"), "assign_ticket", Map.of("ticketId", id, "staffId", 901));

        // then
        assertThat(byPriya.isError()).isTrue();
        assertThat(byAdmin.isError()).as(text(byAdmin)).isNotEqualTo(Boolean.TRUE);
    }
}
