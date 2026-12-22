"""Lets people manage collections of documents."""

from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, Response, UploadFile

from knowledge.collection import service
from knowledge.collection.models import (
    ChangeCollection,
    ChangeReaders,
    Collection,
    CollectionView,
    NewCollection,
    NewPage,
    NewSearchTest,
)
from knowledge.platform.security import (
    Caller,
    read_caller,
    read_internal_caller,
    require_role,
)

router = APIRouter()
Person = Annotated[Caller, Depends(read_caller)]
Editor = Annotated[Caller, Depends(require_role("builder", "admin"))]
Service = Annotated[Caller, Depends(read_internal_caller)]


@router.get("/internal/collections")
def names(caller: Service) -> list[str]:
    """The names that an agent may use. The studio checks a design against them."""
    return [collection.name for collection in service.list_collections(caller)]


@router.get("/v1/collections")
def list_collections(caller: Person) -> list[Collection]:
    """All collections."""
    return service.list_collections(caller)


@router.post("/v1/collections", status_code=201)
def create(caller: Editor, new: NewCollection) -> CollectionView:
    """A new collection."""
    return service.create(caller, new)


@router.get("/v1/collections/{collection_id}")
def read(caller: Person, collection_id: UUID) -> CollectionView:
    """One collection."""
    return service.read(caller, collection_id)


@router.put("/v1/collections/{collection_id}")
def change(caller: Editor, collection_id: UUID, new: ChangeCollection) -> CollectionView:
    """New readers or a new description."""
    return service.change(caller, collection_id, new)


@router.delete("/v1/collections/{collection_id}", status_code=204)
def delete(caller: Editor, collection_id: UUID) -> None:
    """Removes a collection."""
    service.delete(caller, collection_id)


@router.post("/v1/collections/{collection_id}/files", status_code=201)
def add_file(caller: Editor, collection_id: UUID, file: UploadFile) -> CollectionView:
    """Adds a document."""
    content = file.file.read(service.LARGEST_FILE + 1)
    return service.add_file(caller, collection_id, file.filename or "", content)


@router.post("/v1/collections/{collection_id}/pages", status_code=201)
def add_page(caller: Editor, collection_id: UUID, new: NewPage) -> CollectionView:
    """Adds a web page."""
    return service.add_page(caller, collection_id, new.address)


@router.post("/v1/collections/{collection_id}/load", status_code=202)
def load_again(caller: Editor, collection_id: UUID) -> CollectionView:
    """Loads everything again."""
    return service.load_again(caller, collection_id)


@router.post("/v1/collections/{collection_id}/tests", status_code=201)
def add_test(caller: Editor, collection_id: UUID, new: NewSearchTest) -> CollectionView:
    """Adds a search test."""
    return service.add_test(caller, collection_id, new)


@router.delete("/v1/search-tests/{test_id}", status_code=204)
def delete_test(caller: Editor, test_id: UUID) -> None:
    """Removes a search test."""
    service.delete_test(caller, test_id)


@router.get("/v1/sources/{source_id}/file")
def read_file(caller: Editor, source_id: UUID) -> Response:
    """The original file, always as a download so that a browser never runs it."""
    headers = {"Content-Disposition": "attachment", "X-Content-Type-Options": "nosniff"}
    return Response(
        service.read_file(caller, source_id), media_type="application/octet-stream", headers=headers
    )


@router.put("/v1/sources/{source_id}/readers", status_code=204)
def change_readers(caller: Editor, source_id: UUID, new: ChangeReaders) -> None:
    """Changes who may read one source."""
    service.change_readers(caller, source_id, new.readers)


@router.delete("/v1/sources/{source_id}", status_code=204)
def delete_source(caller: Editor, source_id: UUID) -> None:
    """Removes a source."""
    service.delete_source(caller, source_id)
