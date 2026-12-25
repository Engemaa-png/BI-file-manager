package com.engemaa.fileflow.app.automation

import com.engemaa.fileflow.core.automation.RefusalReason
import com.engemaa.fileflow.core.automation.RunOutcome
import org.json.JSONObject

/**
 * What a run did, kept as facts in the record's JSON.
 *
 * The record used to keep the finished sentence ("moved to /Download"), which said English in
 * every language and said the language of the build that wrote it rather than the one the
 * phone is in now. It keeps the kind and its arguments instead, and the screen words the line
 * when it reads it.
 *
 * A record written by an older build holds a plain string, and that is read back as
 * [RunOutcome.Legacy]: the words of that build are the only thing the record has, and showing
 * them is more honest than guessing what they meant.
 */
internal object RunOutcomeJson {

    fun encode(outcome: RunOutcome): JSONObject = when (outcome) {
        is RunOutcome.Moved -> kind("moved").put("to", outcome.to)
        is RunOutcome.Copied -> kind("copied")
            .put("to", outcome.to)
            .put("attempts", outcome.attempts)
        is RunOutcome.Renamed -> kind("renamed").put("to", outcome.to)
        is RunOutcome.Tagged -> kind("tagged").put("tag", outcome.tag)
        RunOutcome.InBin -> kind("inBin")
        RunOutcome.DeletedForGood -> kind("deleted")
        RunOutcome.WaitingForApproval -> kind("waitingForApproval")
        is RunOutcome.InCollection -> kind("collection").put("name", outcome.name)
        RunOutcome.InFavourites -> kind("favourites")
        is RunOutcome.Compressed -> kind("compressed").put("to", outcome.to)
        is RunOutcome.Unpacked -> kind("unpacked")
            .put("files", outcome.files)
            .put("into", outcome.into)
            .put("failed", outcome.failed)
        RunOutcome.ReportWritten -> kind("reportWritten")
        is RunOutcome.StoppedAbove -> kind("stoppedAbove")
            .put("matched", outcome.matched)
            .put("limit", outcome.limit)
        is RunOutcome.Said -> kind("said").put("text", outcome.text)
        is RunOutcome.Legacy -> kind("said").put("text", outcome.text)
        is RunOutcome.Refused -> kind("refused").put("reason", reason(outcome.reason))
    }

    /** A record's item: a string from an older build, or the object this build writes. */
    fun decode(value: Any?): RunOutcome {
        val json = value as? JSONObject ?: return RunOutcome.Legacy(value?.toString().orEmpty())
        return when (json.optString("k")) {
            "moved" -> RunOutcome.Moved(json.optString("to"))
            "copied" -> RunOutcome.Copied(json.optString("to"), json.optInt("attempts", 1))
            "renamed" -> RunOutcome.Renamed(json.optString("to"))
            "tagged" -> RunOutcome.Tagged(json.optString("tag"))
            "inBin" -> RunOutcome.InBin
            "deleted" -> RunOutcome.DeletedForGood
            "waitingForApproval" -> RunOutcome.WaitingForApproval
            "collection" -> RunOutcome.InCollection(json.optString("name"))
            "favourites" -> RunOutcome.InFavourites
            "compressed" -> RunOutcome.Compressed(json.optString("to"))
            "unpacked" -> RunOutcome.Unpacked(
                files = json.optInt("files", 0),
                into = json.optString("into"),
                failed = json.optInt("failed", 0),
            )
            "reportWritten" -> RunOutcome.ReportWritten
            "stoppedAbove" -> RunOutcome.StoppedAbove(
                matched = json.optInt("matched", 0),
                limit = json.optInt("limit", 0),
            )
            "said" -> RunOutcome.Said(json.optString("text"))
            "refused" -> RunOutcome.Refused(reason(json.optJSONObject("reason")))
            else -> RunOutcome.Legacy(json.toString())
        }
    }

    private fun kind(name: String): JSONObject = JSONObject().put("k", name)

    private fun rkind(name: String): JSONObject = JSONObject().put("r", name)

    private fun reason(reason: RefusalReason): JSONObject = when (reason) {
        RefusalReason.BinUnavailable -> rkind("binUnavailable")
        RefusalReason.BinCopyKeptFileStays -> rkind("binCopyKept")
        RefusalReason.BinSwitchedOff -> rkind("binSwitchedOff")
        RefusalReason.DeleteFailed -> rkind("deleteFailed")
        RefusalReason.DeleteNeedsApproval -> rkind("deleteNeedsApproval")
        RefusalReason.OriginalUnreadable -> rkind("originalUnreadable")
        is RefusalReason.CopyMissing -> rkind("copyMissing").put("path", reason.path)
        is RefusalReason.CopyDifferentSize -> rkind("copyDifferentSize").put("path", reason.path)
        is RefusalReason.CopyDifferentBytes -> rkind("copyDifferentBytes").put("path", reason.path)
        RefusalReason.PatternLeftNameEmpty -> rkind("patternLeftNameEmpty")
        RefusalReason.NameNotUsable -> rkind("nameNotUsable")
        RefusalReason.NameTaken -> rkind("nameTaken")
        RefusalReason.RenameFailed -> rkind("renameFailed")
        RefusalReason.MoveNeedsFullPath -> rkind("moveNeedsFullPath")
        RefusalReason.AlreadyInThatFolder -> rkind("alreadyInThatFolder")
        RefusalReason.DestinationNotMade -> rkind("destinationNotMade")
        is RefusalReason.CopySizeDiffers -> rkind("copySizeDiffers").put("to", reason.to)
        RefusalReason.CopyKeptOriginalStays -> rkind("copyKeptOriginalStays")
        is RefusalReason.MoveFailed -> rkind("moveFailed").put("detail", reason.detail)
        RefusalReason.CopyNoDestination -> rkind("copyNoDestination")
        is RefusalReason.WouldCopyIntoWatched -> rkind("wouldCopyIntoWatched")
            .put("folder", reason.folder)
        is RefusalReason.CopyFailed -> rkind("copyFailed").put("attempts", reason.attempts)
        RefusalReason.AlreadyCopiedOnce -> rkind("alreadyCopiedOnce")
        RefusalReason.ZipFolderNotMade -> rkind("zipFolderNotMade")
        is RefusalReason.ZipFailed -> rkind("zipFailed").put("detail", reason.detail)
        RefusalReason.UnpackFolderNotMade -> rkind("unpackFolderNotMade")
        RefusalReason.ArchiveFolderNotMade -> rkind("archiveFolderNotMade")
        RefusalReason.ArchiveHeldNothing -> rkind("archiveHeldNothing")
        is RefusalReason.UnpackFailed -> rkind("unpackFailed").put("detail", reason.detail)
        RefusalReason.TagNoName -> rkind("tagNoName")
        RefusalReason.TagsUnreachable -> rkind("tagsUnreachable")
        RefusalReason.TagNotAdded -> rkind("tagNotAdded")
        RefusalReason.FavouritesUnreachable -> rkind("favouritesUnreachable")
        RefusalReason.FavouriteNotAdded -> rkind("favouriteNotAdded")
        RefusalReason.CollectionNoName -> rkind("collectionNoName")
        RefusalReason.CollectionsUnreachable -> rkind("collectionsUnreachable")
        RefusalReason.CollectionNotAdded -> rkind("collectionNotAdded")
        RefusalReason.NoIndexGroupChosen -> rkind("noIndexGroupChosen")
        RefusalReason.ReindexUnavailable -> rkind("reindexUnavailable")
        is RefusalReason.ReindexFailed -> rkind("reindexFailed").put("line", reason.line)
        RefusalReason.ReportNotWritten -> rkind("reportNotWritten")
        RefusalReason.ReportFolderNotMade -> rkind("reportFolderNotMade")
    }

    private fun reason(json: JSONObject?): RefusalReason {
        val r = json ?: return RefusalReason.DeleteFailed
        return when (r.optString("r")) {
            "binUnavailable" -> RefusalReason.BinUnavailable
            "binCopyKept" -> RefusalReason.BinCopyKeptFileStays
            "binSwitchedOff" -> RefusalReason.BinSwitchedOff
            "deleteFailed" -> RefusalReason.DeleteFailed
            "deleteNeedsApproval" -> RefusalReason.DeleteNeedsApproval
            "originalUnreadable" -> RefusalReason.OriginalUnreadable
            "copyMissing" -> RefusalReason.CopyMissing(r.optString("path"))
            "copyDifferentSize" -> RefusalReason.CopyDifferentSize(r.optString("path"))
            "copyDifferentBytes" -> RefusalReason.CopyDifferentBytes(r.optString("path"))
            "patternLeftNameEmpty" -> RefusalReason.PatternLeftNameEmpty
            "nameNotUsable" -> RefusalReason.NameNotUsable
            "nameTaken" -> RefusalReason.NameTaken
            "renameFailed" -> RefusalReason.RenameFailed
            "moveNeedsFullPath" -> RefusalReason.MoveNeedsFullPath
            "alreadyInThatFolder" -> RefusalReason.AlreadyInThatFolder
            "destinationNotMade" -> RefusalReason.DestinationNotMade
            "copySizeDiffers" -> RefusalReason.CopySizeDiffers(r.optString("to"))
            "copyKeptOriginalStays" -> RefusalReason.CopyKeptOriginalStays
            "moveFailed" -> RefusalReason.MoveFailed(r.optString("detail"))
            "copyNoDestination" -> RefusalReason.CopyNoDestination
            "wouldCopyIntoWatched" -> RefusalReason.WouldCopyIntoWatched(r.optString("folder"))
            "copyFailed" -> RefusalReason.CopyFailed(r.optInt("attempts", 1))
            "alreadyCopiedOnce" -> RefusalReason.AlreadyCopiedOnce
            "zipFolderNotMade" -> RefusalReason.ZipFolderNotMade
            "zipFailed" -> RefusalReason.ZipFailed(r.optString("detail"))
            "unpackFolderNotMade" -> RefusalReason.UnpackFolderNotMade
            "archiveFolderNotMade" -> RefusalReason.ArchiveFolderNotMade
            "archiveHeldNothing" -> RefusalReason.ArchiveHeldNothing
            "unpackFailed" -> RefusalReason.UnpackFailed(r.optString("detail"))
            "tagNoName" -> RefusalReason.TagNoName
            "tagsUnreachable" -> RefusalReason.TagsUnreachable
            "tagNotAdded" -> RefusalReason.TagNotAdded
            "favouritesUnreachable" -> RefusalReason.FavouritesUnreachable
            "favouriteNotAdded" -> RefusalReason.FavouriteNotAdded
            "collectionNoName" -> RefusalReason.CollectionNoName
            "collectionsUnreachable" -> RefusalReason.CollectionsUnreachable
            "collectionNotAdded" -> RefusalReason.CollectionNotAdded
            "noIndexGroupChosen" -> RefusalReason.NoIndexGroupChosen
            "reindexUnavailable" -> RefusalReason.ReindexUnavailable
            "reindexFailed" -> RefusalReason.ReindexFailed(r.optString("line"))
            "reportNotWritten" -> RefusalReason.ReportNotWritten
            "reportFolderNotMade" -> RefusalReason.ReportFolderNotMade
            else -> RefusalReason.DeleteFailed
        }
    }
}
