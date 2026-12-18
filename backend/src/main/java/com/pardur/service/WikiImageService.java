package com.pardur.service;

import com.pardur.dto.request.UpdateWikiImageRequest;
import com.pardur.dto.response.WikiImageDto;
import com.pardur.exception.ResourceNotFoundException;
import com.pardur.model.WikiEntry;
import com.pardur.model.WikiImage;
import com.pardur.repository.WikiEntryRepository;
import com.pardur.repository.WikiImageRepository;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

@Service
public class WikiImageService {

    private static final long MAX_BYTES = 10L * 1024 * 1024; // 10 MB

    private final WikiImageRepository imageRepository;
    private final WikiEntryRepository entryRepository;
    private final WorldPermissionChecker checker;

    public WikiImageService(WikiImageRepository imageRepository, WikiEntryRepository entryRepository, WorldPermissionChecker checker) {
        this.imageRepository = imageRepository;
        this.entryRepository = entryRepository;
        this.checker = checker;
    }

    /** Checks ownership and current world permissions before downloading or storing a new image. */
    @Transactional(readOnly = true)
    public void requireUploadAccess(Integer entryId, Authentication auth) {
        requireEditableEntry(entryId, auth);
    }

    /** Attaches a validated WebP image from a normal multipart upload. */
    @Transactional
    public WikiImageDto upload(Integer entryId, MultipartFile file, String caption,
                               Authentication auth) throws IOException {
        if (file.getSize() > MAX_BYTES)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image exceeds 10 MB");
        return store(requireEditableEntry(entryId, auth), file.getBytes(), caption, null);
    }

    /** Attaches image bytes received via MCP, preserving the existing wiki entry. */
    @Transactional
    public NamedUpload uploadFromChat(Integer entryId, byte[] data, String caption, Authentication auth) {
        WikiEntry entry = requireEditableEntry(entryId, auth);
        String name = WikiImageName.create(entry.getTitle(), entryId);
        return new NamedUpload(store(entry, data, caption, name), name);
    }

    public record NamedUpload(WikiImageDto image, String fileName) {}
    public record Download(byte[] data, String fileName) {}

    private WikiImageDto store(WikiEntry entry, byte[] data, String caption, String name) {
        if (caption != null && caption.length() > 255)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Caption exceeds 255 characters");
        byte[] webpBytes = WebpImages.convert(data, MAX_BYTES);
        WikiImage image = new WikiImage();
        image.setEntry(entry);
        image.setData(name == null ? webpBytes : WikiImageName.append(webpBytes, name, MAX_BYTES));
        image.setCaption(caption);
        image.setSortOrder(entry.getImages().size());
        WikiImage saved = imageRepository.save(image);
        return new WikiImageDto(saved.getId(), saved.getCaption(), saved.getSortOrder());
    }

    @Transactional(readOnly = true)
    public Download getImageData(Integer imageId, Authentication auth) {
        WikiImage image = imageRepository.findById(imageId)
                .orElseThrow(() -> new ResourceNotFoundException("Image not found: " + imageId));
        WikiEntry entry = image.getEntry();
        checker.requireRead(entry.getWorld(), auth);
        return new Download(image.getData(), WikiImageName.read(image.getData()));
    }

    @Transactional
    public WikiImageDto update(Integer imageId, UpdateWikiImageRequest req,
                               Authentication auth) {
        WikiImage image = imageRepository.findById(imageId)
                .orElseThrow(() -> new ResourceNotFoundException("Image not found: " + imageId));
        checkOwnership(image.getEntry(), auth);
        if (req.getCaption() != null) image.setCaption(req.getCaption());
        if (req.getSortOrder() != null) image.setSortOrder(req.getSortOrder());
        WikiImage saved = imageRepository.save(image);
        return new WikiImageDto(saved.getId(), saved.getCaption(), saved.getSortOrder());
    }

    @Transactional
    public void delete(Integer imageId, Authentication auth) {
        WikiImage image = imageRepository.findById(imageId)
                .orElseThrow(() -> new ResourceNotFoundException("Image not found: " + imageId));
        checkOwnership(image.getEntry(), auth);
        imageRepository.delete(image);
    }

    private void checkOwnership(WikiEntry entry, Authentication auth) {
        checker.requireEdit(entry.getWorld(), auth);
        if (WorldPermissionChecker.isAdmin(auth)) return;
        Integer currentUserId = WorldPermissionChecker.resolveUserId(auth);
        if (entry.getCreatedBy() == null || !entry.getCreatedBy().getId().equals(currentUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your wiki entry");
        }
    }

    private WikiEntry requireEditableEntry(Integer entryId, Authentication auth) {
        Integer userId = WorldPermissionChecker.resolveUserId(auth);
        if (userId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        WikiEntry entry = entryRepository.findById(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Wiki entry not found: " + entryId));
        checkOwnership(entry, auth);
        return entry;
    }
}
