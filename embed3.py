from PIL import Image
import imagehash

# Open images
image1 = Image.open("pic0_535.png")
image2 = Image.open("pic0_195.png")

# Compute perceptual hashes
hash1 = imagehash.phash(image1)
hash2 = imagehash.phash(image2)

# Calculate the Hamming distance between hashes
difference = hash1 - hash2
print("Perceptual hash difference:", difference)
