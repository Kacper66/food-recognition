package com.example.rozpoznawaniedan

import android.os.Parcel
import android.os.Parcelable

data class Recipe(
    val id: String,
    val title: String,
    val image: String,
    val description: String,
    val ingredients: List<String>,
    val instructions: List<String>
) : Parcelable {
    override fun describeContents(): Int {
        return 0
    }

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(id)
        dest.writeString(title)
        dest.writeString(image)
        dest.writeString(description)
        dest.writeStringList(ingredients)
        dest.writeStringList(instructions)
    }

    companion object CREATOR : Parcelable.Creator<Recipe> {
        override fun createFromParcel(parcel: Parcel): Recipe {
            return Recipe(
                parcel.readString() ?: "",
                parcel.readString() ?: "",
                parcel.readString() ?: "",
                parcel.readString() ?: "",
                parcel.createStringArrayList() ?: emptyList(),
                parcel.createStringArrayList() ?: emptyList()
            )
        }

        override fun newArray(size: Int): Array<Recipe?> {
            return arrayOfNulls(size)
        }
    }
}
