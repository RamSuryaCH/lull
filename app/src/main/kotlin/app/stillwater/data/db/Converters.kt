package app.stillwater.data.db

import androidx.room.TypeConverter
import app.stillwater.domain.BlockMode
import app.stillwater.domain.IntentionType
import app.stillwater.domain.SessionState

class Converters {
    @TypeConverter fun listToString(v: List<String>): String = v.joinToString(",")
    @TypeConverter fun stringToList(v: String): List<String> = if (v.isEmpty()) emptyList() else v.split(",")
    @TypeConverter fun blockMode(v: BlockMode): String = v.name
    @TypeConverter fun toBlockMode(v: String): BlockMode = BlockMode.valueOf(v)
    @TypeConverter fun intentionType(v: IntentionType): String = v.name
    @TypeConverter fun toIntentionType(v: String): IntentionType = IntentionType.valueOf(v)
    @TypeConverter fun sessionState(v: SessionState): String = v.name
    @TypeConverter fun toSessionState(v: String): SessionState = SessionState.valueOf(v)
}
