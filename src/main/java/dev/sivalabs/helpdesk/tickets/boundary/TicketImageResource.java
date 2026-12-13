package dev.sivalabs.helpdesk.tickets.boundary;

import static dev.sivalabs.helpdesk.shell.boundary.SignedIn.principal;

import dev.sivalabs.helpdesk.shared.ResourceNotFoundException;
import dev.sivalabs.helpdesk.tickets.control.TicketService;
import java.time.Duration;
import org.apache.wicket.injection.Injector;
import org.apache.wicket.request.http.WebResponse;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.request.resource.AbstractResource;
import org.apache.wicket.request.resource.ContentDisposition;
import org.apache.wicket.request.resource.IResource;
import org.apache.wicket.request.resource.ResourceReference;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.apache.wicket.util.string.StringValueConversionException;

/**
 * An image attached to a ticket, at {@code /tickets/{id}/attachments/{attachmentId}}, for those who may view the
 * ticket (R2.6). Served with the type detected when it was stored, inline, and cached by the browser only.
 */
public class TicketImageResource extends AbstractResource {

    /** The resource as the application mounts it. */
    public static final ResourceReference REFERENCE = new ResourceReference(TicketImageResource.class, "image") {
        @Override
        public IResource getResource() {
            return new TicketImageResource();
        }
    };

    @SpringBean
    private TicketService ticketService;

    TicketImageResource() {
        Injector.get().inject(this);
    }

    static PageParameters parametersFor(long ticketId, long attachmentId) {
        return new PageParameters().set("id", ticketId).set("attachmentId", attachmentId);
    }

    @Override
    protected ResourceResponse newResourceResponse(Attributes attributes) {
        var image = ticketService.getAttachment(idIn(attributes, "id"), idIn(attributes, "attachmentId"), principal());
        var response = new ResourceResponse();
        response.setContentType(image.contentType());
        response.setFileName(image.fileName());
        response.setContentDisposition(ContentDisposition.INLINE);
        response.setCacheDuration(Duration.ofHours(1));
        response.setCacheScope(WebResponse.CacheScope.PRIVATE);
        response.setWriteCallback(new WriteCallback() {
            @Override
            public void writeData(Attributes attributes) {
                attributes.getResponse().write(image.data());
            }
        });
        return response;
    }

    private static long idIn(Attributes attributes, String name) {
        try {
            return attributes.getParameters().get(name).toLong();
        } catch (StringValueConversionException e) {
            throw new ResourceNotFoundException("No such image: " + attributes.getParameters());
        }
    }
}
